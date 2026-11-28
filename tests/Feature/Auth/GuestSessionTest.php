<?php

use App\Enums\BlockType;
use App\Enums\OtpPurpose;
use App\Models\BlockedContact;
use App\Models\Driver;
use App\Models\Guest;
use App\Models\OtpCode;
use App\Support\Settings;
use Illuminate\Support\Facades\Hash;

function guestPayload(array $overrides = []): array
{
    return array_merge([
        'device_uuid' => '0b9f3c7e-2d4a-4b8e-9a51-6c1f0e2d3a4b',
        'name' => 'Juan Dela Cruz',
        'phone' => '0917-123 4567',
    ], $overrides);
}

it('creates a guest session with a normalized phone and a guest token', function () {
    $res = $this->postJson('/api/v1/guest/session', guestPayload())
        ->assertCreated()
        ->assertJsonStructure(['token', 'guest' => ['id', 'device_uuid', 'name', 'phone']])
        ->assertJsonPath('guest.phone', '+639171234567');

    $guest = Guest::query()->sole();
    expect($guest->tokens()->sole()->abilities)->toBe(['guest']);

    $this->withToken($res->json('token'))->getJson('/api/v1/guest/me')->assertOk()->assertJsonPath('data.name', 'Juan Dela Cruz');
});

it('updates the same device instead of creating a duplicate guest', function () {
    $this->postJson('/api/v1/guest/session', guestPayload())->assertCreated();
    $this->postJson('/api/v1/guest/session', guestPayload(['name' => 'Juan D.', 'phone' => '+639181112222']))
        ->assertOk()
        ->assertJsonPath('guest.name', 'Juan D.')
        ->assertJsonPath('guest.phone', '+639181112222');

    expect(Guest::query()->count())->toBe(1)
        ->and(Guest::query()->sole()->tokens()->count())->toBe(1);
});

it('rejects invalid mobile numbers', function (string $phone) {
    $this->postJson('/api/v1/guest/session', guestPayload(['phone' => $phone]))
        ->assertStatus(422)
        ->assertJsonPath('code', 'VALIDATION_FAILED')
        ->assertJsonValidationErrors('phone');
})->with(['12345', '0817 123 4567', '+1 202 555 0101', '09171234']);

it('blocks a phone in blocked_contacts with code BLOCKED', function () {
    BlockedContact::query()->create(['type' => BlockType::Phone, 'value' => '+639171234567', 'reason' => 'Abuse']);

    $this->postJson('/api/v1/guest/session', guestPayload())
        ->assertForbidden()
        ->assertJsonPath('code', 'BLOCKED');
});

it('blocks a device in blocked_contacts', function () {
    BlockedContact::query()->create(['type' => BlockType::Device, 'value' => guestPayload()['device_uuid'], 'reason' => 'Abuse']);

    $this->postJson('/api/v1/guest/session', guestPayload(['phone' => '09990001111']))
        ->assertForbidden()
        ->assertJsonPath('code', 'BLOCKED');
});

it('blocks while blocked_until is in the future, and allows again after', function () {
    Guest::factory()->create(['device_uuid' => guestPayload()['device_uuid'], 'phone' => '+639171234567', 'blocked_until' => now()->addDays(3)]);

    $this->postJson('/api/v1/guest/session', guestPayload())->assertForbidden()->assertJsonPath('code', 'BLOCKED');

    $this->travel(4)->days();
    $this->postJson('/api/v1/guest/session', guestPayload())->assertOk();
});

it('ignores expired blocks', function () {
    BlockedContact::query()->create(['type' => BlockType::Phone, 'value' => '+639171234567', 'reason' => 'Old', 'expires_at' => now()->subDay()]);

    $this->postJson('/api/v1/guest/session', guestPayload())->assertCreated();
});

it('re-checks blocks on every guest request', function () {
    $token = $this->postJson('/api/v1/guest/session', guestPayload())->json('token');
    BlockedContact::query()->create(['type' => BlockType::Phone, 'value' => '+639171234567', 'reason' => 'Abuse']);

    $this->withToken($token)->getJson('/api/v1/guest/me')->assertForbidden()->assertJsonPath('code', 'BLOCKED');
});

it('asks for OTP only when require_passenger_otp is on', function () {
    Settings::set('require_passenger_otp', true);

    $this->postJson('/api/v1/guest/session', guestPayload())
        ->assertForbidden()
        ->assertJsonPath('code', 'OTP_REQUIRED');

    OtpCode::query()->create([
        'phone' => '+639171234567', 'purpose' => OtpPurpose::GuestVerify,
        'code_hash' => Hash::make('123456'), 'expires_at' => now()->addMinutes(5),
    ]);

    $this->postJson('/api/v1/guest/session', guestPayload(['otp_code' => '123456']))
        ->assertCreated()
        ->assertJsonPath('guest.phone_verified', true);
});

it('does not offer guest OTP while the setting is off', function () {
    $this->postJson('/api/v1/guest/otp/request', ['phone' => '09171234567'])
        ->assertStatus(409)
        ->assertJsonPath('code', 'OTP_NOT_REQUIRED');
});

it('lets a guest edit name and phone', function () {
    $token = $this->postJson('/api/v1/guest/session', guestPayload())->json('token');

    $this->withToken($token)->putJson('/api/v1/guest/profile', ['name' => 'Maria', 'phone' => '09281234567'])
        ->assertOk()
        ->assertJsonPath('data.name', 'Maria')
        ->assertJsonPath('data.phone', '+639281234567');
});

it('does not accept a driver token on guest endpoints', function () {
    $driver = Driver::factory()->approved()->create();
    $token = $driver->user->createToken('driver', ['driver'])->plainTextToken;

    $this->withToken($token)->getJson('/api/v1/guest/me')->assertForbidden()->assertJsonPath('code', 'FORBIDDEN');
});
