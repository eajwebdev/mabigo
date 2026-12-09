<?php

use App\Livewire\Admin\SettingsPage;
use App\Models\AuditLog;
use App\Models\Setting;
use App\Models\User;
use App\Services\Google\GoogleIdentity;
use App\Services\Google\GoogleIdTokenVerifier;
use App\Services\Sms\LogSmsSender;
use App\Services\Sms\SemaphoreSmsSender;
use App\Services\Sms\SmsGateway;
use App\Services\Sms\SmsSender;
use App\Services\Sms\UniSmsSender;
use App\Support\Settings;
use Illuminate\Http\Client\Request;
use Illuminate\Support\Facades\Http;
use Livewire\Livewire;

function smsAsProduction(): void
{
    app()['env'] = 'production';
}

function smsFakeGoogle(string $sub = 'g-sms-1', string $name = 'Pedro Santos'): void
{
    config(['services.google.client_id' => 'web-client.apps.googleusercontent.com']);
    test()->mock(GoogleIdTokenVerifier::class)->shouldReceive('verify')->andReturn(new GoogleIdentity($sub, 'pedro@gmail.com', $name));
}

// ------------------------------------------------------------ providers

it('sends through UniSMS with basic auth and a JSON body', function () {
    Http::fake(['unismsapi.com/*' => Http::response(['message' => ['status' => 'pending']], 201)]);

    (new UniSmsSender('sk_test', 'MABIGO'))->send('+639171234567', 'Hello');

    Http::assertSent(fn (Request $r) => $r->url() === 'https://unismsapi.com/api/sms'
        && $r->hasHeader('Authorization', 'Basic '.base64_encode('sk_test:'))
        && $r['recipient'] === '+639171234567' && $r['content'] === 'Hello' && $r['sender_id'] === 'MABIGO');
});

it('picks the provider and the encrypted key saved by an admin', function () {
    expect(app(SmsSender::class))->toBeInstanceOf(LogSmsSender::class);

    Settings::set('sms_provider', 'unisms');
    Settings::setSecret('sms_api_key', 'sk_live_123');

    expect(app(SmsSender::class))->toBeInstanceOf(UniSmsSender::class)
        ->and(SmsGateway::apiKey())->toBe('sk_live_123')
        ->and(SmsGateway::isConfigured())->toBeTrue()
        // stored encrypted, never in plain text
        ->and(Setting::query()->where('key', 'sms_api_key')->value('value'))->not->toContain('sk_live_123');

    Settings::set('sms_provider', 'semaphore');
    expect(app(SmsSender::class))->toBeInstanceOf(SemaphoreSmsSender::class);
});

// ------------------------------------------------------------ admin

it('lets an admin choose UniSMS, save the key and send a test SMS', function () {
    Http::fake(['unismsapi.com/*' => Http::response([], 201)]);
    $this->withoutVite();
    $this->actingAs(User::factory()->superAdmin()->create());

    Livewire::test(SettingsPage::class)
        ->set('smsProvider', 'unisms')
        ->set('smsApiKey', 'sk_admin_key')
        ->set('smsSender', 'MABIGO')
        ->call('saveSms')
        ->assertHasNoErrors()
        ->assertSet('smsApiKey', '')
        ->set('testPhone', '0917 123 4567')
        ->call('sendTestSms')
        ->assertHasNoErrors();

    expect(SmsGateway::provider())->toBe('unisms')
        ->and(SmsGateway::apiKey())->toBe('sk_admin_key')
        ->and(json_encode(AuditLog::query()->where('action', 'settings.sms_updated')->sole()->changes))->not->toContain('sk_admin_key');
    Http::assertSent(fn (Request $r) => $r['recipient'] === '+639171234567');
});

it('asks for an API key before turning a provider on', function () {
    $this->withoutVite();
    $this->actingAs(User::factory()->superAdmin()->create());

    Livewire::test(SettingsPage::class)
        ->set('smsProvider', 'semaphore')
        ->call('saveSms')
        ->assertHasErrors('smsApiKey');

    expect(SmsGateway::provider())->toBe('log');
});

// ------------------------------------------------------------ Google when SMS is not set

it('tells the apps when SMS is not available in production', function () {
    $this->getJson('/api/v1/config')->assertJsonPath('sms_ready', true); // developer PC: codes in the log

    smsAsProduction();
    Settings::set('require_passenger_otp', true);

    $this->getJson('/api/v1/config')
        ->assertJsonPath('sms_ready', false)
        ->assertJsonPath('require_passenger_otp', false); // cannot be required without SMS

    $this->postJson('/api/v1/driver/otp/request', ['phone' => '0917 123 4567'])
        ->assertStatus(503)->assertJsonPath('code', 'SMS_UNAVAILABLE');
});

it('signs up a driver with Google and a typed number when SMS is not set', function () {
    smsAsProduction();
    smsFakeGoogle();

    $this->postJson('/api/v1/driver/google', ['google_id_token' => 't'])
        ->assertOk()->assertJsonPath('linked', false)->assertJsonPath('phone_required', true);

    $this->postJson('/api/v1/driver/google', ['google_id_token' => 't', 'phone' => '0917 555 0001'])
        ->assertOk()->assertJsonPath('linked', true)->assertJsonStructure(['token', 'driver']);

    $user = User::query()->where('phone', '+639175550001')->sole();
    expect($user->google_sub)->toBe('g-sms-1')
        ->and($user->phone_verified_at)->toBeNull()
        ->and($user->driver->full_name)->toBe('Pedro Santos');

    // Next time the same Google account signs straight in.
    $this->postJson('/api/v1/driver/google', ['google_id_token' => 't'])->assertOk()->assertJsonPath('linked', true);
});

it('does not let a typed number take over an existing driver', function () {
    smsAsProduction();
    User::factory()->create(['phone' => '+639175550002', 'role' => 'driver']);
    smsFakeGoogle('g-other');

    $this->postJson('/api/v1/driver/google', ['google_id_token' => 't', 'phone' => '0917 555 0002'])
        ->assertStatus(409)->assertJsonPath('code', 'PHONE_IN_USE');
});

it('still requires the SMS code before linking Google once SMS is set', function () {
    smsAsProduction();
    Settings::set('sms_provider', 'semaphore');
    Settings::setSecret('sms_api_key', 'key');
    smsFakeGoogle();

    $this->postJson('/api/v1/driver/google', ['google_id_token' => 't', 'phone' => '0917 555 0003'])
        ->assertOk()->assertJsonPath('linked', false)->assertJsonPath('phone_required', false);

    expect(User::query()->where('phone', '+639175550003')->exists())->toBeFalse();
});
