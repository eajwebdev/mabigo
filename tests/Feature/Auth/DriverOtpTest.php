<?php

use App\Enums\DriverStatus;
use App\Enums\OtpPurpose;
use App\Enums\UserRole;
use App\Jobs\SendSms;
use App\Models\OtpCode;
use App\Models\User;
use Illuminate\Support\Facades\Bus;
use Illuminate\Support\Facades\Hash;

function seedOtp(string $phone = '+639171234567', string $code = '123456', array $attrs = []): OtpCode
{
    return OtpCode::query()->create(array_merge([
        'phone' => $phone, 'purpose' => OtpPurpose::DriverLogin,
        'code_hash' => Hash::make($code), 'expires_at' => now()->addMinutes(5),
    ], $attrs));
}

it('sends a 6-digit code by SMS', function () {
    Bus::fake([SendSms::class]);

    $res = $this->postJson('/api/v1/driver/otp/request', ['phone' => '09171234567'])
        ->assertOk()
        ->assertJsonPath('expires_in', 300);

    $code = $res->json('debug_code'); // local/debug only
    expect($code)->toMatch('/^\d{6}$/');

    Bus::assertDispatched(SendSms::class, fn (SendSms $job) => $job->phone === '+639171234567' && str_contains($job->message, $code));
    expect(Hash::check($code, OtpCode::query()->sole()->code_hash))->toBeTrue();
});

it('never returns the code when debug is off', function () {
    Bus::fake();
    config(['app.debug' => false]);

    $this->postJson('/api/v1/driver/otp/request', ['phone' => '09171234567'])
        ->assertOk()
        ->assertJsonMissingPath('debug_code');
});

it('limits code requests to 3 per 10 minutes per phone', function () {
    Bus::fake();

    foreach (range(1, 3) as $i) {
        $this->postJson('/api/v1/driver/otp/request', ['phone' => '09171234567'])->assertOk();
    }

    $this->postJson('/api/v1/driver/otp/request', ['phone' => '09171234567'])
        ->assertStatus(429)
        ->assertJsonPath('code', 'OTP_RATE_LIMITED');

    $this->travel(11)->minutes();
    $this->postJson('/api/v1/driver/otp/request', ['phone' => '09171234567'])->assertOk();
});

it('creates a driver user and a draft driver on first verify', function () {
    seedOtp();

    $res = $this->postJson('/api/v1/driver/otp/verify', ['phone' => '0917 123 4567', 'code' => '123456'])
        ->assertOk()
        ->assertJsonPath('is_new', true)
        ->assertJsonPath('driver.status', 'draft');

    $user = User::query()->sole();
    expect($user->role)->toBe(UserRole::Driver)
        ->and($user->phone)->toBe('+639171234567')
        ->and($user->driver->status)->toBe(DriverStatus::Draft)
        ->and($user->tokens()->sole()->abilities)->toBe(['driver']);

    $this->withToken($res->json('token'))->getJson('/api/v1/driver/me')->assertOk()->assertJsonPath('data.status', 'draft');
});

it('logs an existing driver back in without a new driver row', function () {
    seedOtp();
    $this->postJson('/api/v1/driver/otp/verify', ['phone' => '09171234567', 'code' => '123456'])->assertOk();

    seedOtp(code: '654321');
    $this->postJson('/api/v1/driver/otp/verify', ['phone' => '09171234567', 'code' => '654321'])
        ->assertOk()
        ->assertJsonPath('is_new', false);

    expect(User::query()->count())->toBe(1);
});

it('rejects a wrong code and counts attempts', function () {
    $otp = seedOtp();

    $this->postJson('/api/v1/driver/otp/verify', ['phone' => '09171234567', 'code' => '000000'])
        ->assertStatus(422)
        ->assertJsonPath('code', 'OTP_INVALID');

    expect($otp->fresh()->attempts)->toBe(1);
});

it('locks the code after 5 wrong attempts', function () {
    seedOtp(attrs: ['attempts' => 5]);

    $this->postJson('/api/v1/driver/otp/verify', ['phone' => '09171234567', 'code' => '123456'])
        ->assertStatus(422)
        ->assertJsonPath('code', 'OTP_TOO_MANY_ATTEMPTS');
});

it('rejects an expired code', function () {
    seedOtp(attrs: ['expires_at' => now()->subMinute()]);

    $this->postJson('/api/v1/driver/otp/verify', ['phone' => '09171234567', 'code' => '123456'])
        ->assertStatus(422)
        ->assertJsonPath('code', 'OTP_EXPIRED');
});

it('does not reuse a code', function () {
    seedOtp();
    $this->postJson('/api/v1/driver/otp/verify', ['phone' => '09171234567', 'code' => '123456'])->assertOk();

    $this->postJson('/api/v1/driver/otp/verify', ['phone' => '09171234567', 'code' => '123456'])
        ->assertStatus(422)
        ->assertJsonPath('code', 'OTP_EXPIRED');
});
