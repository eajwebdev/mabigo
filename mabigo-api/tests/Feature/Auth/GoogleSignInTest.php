<?php

use App\Enums\OtpPurpose;
use App\Enums\UserRole;
use App\Models\Driver;
use App\Models\Guest;
use App\Models\OtpCode;
use App\Models\User;
use App\Services\Google\GoogleIdentity;
use App\Services\Google\GoogleIdTokenVerifier;
use Firebase\JWT\JWT;
use Illuminate\Support\Facades\Cache;
use Illuminate\Support\Facades\Hash;
use Illuminate\Support\Facades\Http;

const GOOGLE_CLIENT = 'web-client.apps.googleusercontent.com';

beforeEach(fn () => config(['services.google.client_id' => GOOGLE_CLIENT]));

function fakeGoogle(string $sub = 'g-100', string $email = 'juan@gmail.com', ?string $name = 'Juan Dela Cruz'): void
{
    test()->mock(GoogleIdTokenVerifier::class)->shouldReceive('verify')->andReturn(new GoogleIdentity($sub, $email, $name));
}

function googleGuest(array $overrides = []): array
{
    return array_merge([
        'device_uuid' => '0b9f3c7e-2d4a-4b8e-9a51-6c1f0e2d3a4b', 'name' => 'Juan Dela Cruz',
        'phone' => '0917 123 4567', 'google_id_token' => 'token',
    ], $overrides);
}

function driverOtp(string $phone = '+639171234567'): void
{
    OtpCode::query()->create(['phone' => $phone, 'purpose' => OtpPurpose::DriverLogin, 'code_hash' => Hash::make('123456'), 'expires_at' => now()->addMinutes(5)]);
}

/** RSA key pair + the JWKS Google would publish for it. */
function googleKeys(string $kid = 'k1'): array
{
    $options = ['private_key_bits' => 2048, 'private_key_type' => OPENSSL_KEYTYPE_RSA];
    foreach ([getenv('OPENSSL_CONF') ?: null, dirname(PHP_BINARY).'/extras/ssl/openssl.cnf'] as $conf) {
        if ($conf && is_file($conf)) {
            $options['config'] = $conf;
        }
    }
    $key = openssl_pkey_new($options);
    $details = openssl_pkey_get_details($key);
    $b64 = fn (string $s) => rtrim(strtr(base64_encode($s), '+/', '-_'), '=');

    return [$key, ['keys' => [['kid' => $kid, 'kty' => 'RSA', 'alg' => 'RS256', 'use' => 'sig', 'n' => $b64($details['rsa']['n']), 'e' => $b64($details['rsa']['e'])]]]];
}

function googleClaims(array $overrides = []): array
{
    return array_merge([
        'iss' => 'https://accounts.google.com', 'aud' => GOOGLE_CLIENT, 'sub' => 'g-100', 'email' => 'Juan@Gmail.com',
        'email_verified' => true, 'name' => 'Juan', 'iat' => time(), 'exp' => time() + 3600,
    ], $overrides);
}

// ---------------------------------------------------------------- config

it('tells the apps whether Google sign-in is available', function () {
    $this->getJson('/api/v1/config')->assertJsonPath('google_client_id', GOOGLE_CLIENT);
    config(['services.google.client_id' => null]);
    $this->getJson('/api/v1/config')->assertJsonPath('google_client_id', null);
    $this->postJson('/api/v1/guest/google', ['google_id_token' => 'x'])->assertStatus(409)->assertJsonPath('code', 'GOOGLE_NOT_CONFIGURED');
});

// ---------------------------------------------------------------- token checks

it('accepts a token signed by Google for this app', function () {
    [$key, $jwks] = googleKeys();
    Http::fake([GoogleIdTokenVerifier::KEYS_URL => Http::response($jwks)]);

    $id = app(GoogleIdTokenVerifier::class)->verify(JWT::encode(googleClaims(), $key, 'RS256', 'k1'));

    expect($id->sub)->toBe('g-100')->and($id->email)->toBe('juan@gmail.com');
});

it('rejects tokens that are not for this app', function (array $claims) {
    [$key, $jwks] = googleKeys();
    Http::fake([GoogleIdTokenVerifier::KEYS_URL => Http::response($jwks)]);

    $this->postJson('/api/v1/guest/google', ['google_id_token' => JWT::encode(googleClaims($claims), $key, 'RS256', 'k1')])
        ->assertStatus(422)->assertJsonPath('code', 'GOOGLE_TOKEN_INVALID');
})->with([
    'another app' => [['aud' => 'other.apps.googleusercontent.com']],
    'another issuer' => [['iss' => 'https://evil.example']],
    'expired' => [['exp' => time() - 3600]],
    'unverified e-mail' => [['email_verified' => false]],
]);

it('rejects forged and malformed tokens', function () {
    [, $jwks] = googleKeys();
    [$attacker] = googleKeys();
    Http::fake([GoogleIdTokenVerifier::KEYS_URL => Http::response($jwks)]);

    foreach ([JWT::encode(googleClaims(), $attacker, 'RS256', 'k1'), 'not-a-token', 'a.b.c', JWT::encode(googleClaims(), str_repeat('s', 64), 'HS256', 'k1')] as $token) {
        $this->postJson('/api/v1/guest/google', ['google_id_token' => $token])->assertStatus(422)->assertJsonPath('code', 'GOOGLE_TOKEN_INVALID');
    }
});

it('refreshes the keys after Google rotates them', function () {
    [$old, $oldJwks] = googleKeys('old');
    [$new, $newJwks] = googleKeys('new');
    Cache::put('google.jwks', $oldJwks, 3600);
    Http::fake([GoogleIdTokenVerifier::KEYS_URL => Http::response($newJwks)]);

    expect(app(GoogleIdTokenVerifier::class)->verify(JWT::encode(googleClaims(), $new, 'RS256', 'new'))->sub)->toBe('g-100');
});

// ---------------------------------------------------------------- passengers

it('still lets passengers start without Google', function () {
    $this->postJson('/api/v1/guest/session', googleGuest(['google_id_token' => null]))->assertCreated()->assertJsonPath('guest.google_email', null);
});

it('fills in the name from Google and links the account to the guest', function () {
    fakeGoogle();

    $this->postJson('/api/v1/guest/google', ['google_id_token' => 'token'])->assertOk()
        ->assertExactJson(['name' => 'Juan Dela Cruz', 'email' => 'juan@gmail.com', 'phone' => null]);
    $this->postJson('/api/v1/guest/session', googleGuest())->assertCreated()->assertJsonPath('guest.google_email', 'juan@gmail.com');

    expect(Guest::query()->sole()->google_sub)->toBe('g-100');
});

it('restores the name and number on a new phone', function () {
    fakeGoogle();
    $this->postJson('/api/v1/guest/session', googleGuest(['name' => 'Juan D.']))->assertCreated();

    $this->postJson('/api/v1/guest/google', ['google_id_token' => 'token'])->assertOk()
        ->assertJsonPath('name', 'Juan D.')->assertJsonPath('phone', '+639171234567');
});

it('blocks a Google account whose other phone is blocked', function () {
    fakeGoogle();
    $this->postJson('/api/v1/guest/session', googleGuest())->assertCreated();
    Guest::query()->sole()->update(['blocked_until' => now()->addDay()]);

    $this->postJson('/api/v1/guest/session', googleGuest(['device_uuid' => '7c9e6679-7425-40de-944b-e07fc1f90ae7', 'phone' => '0918 000 1111']))
        ->assertForbidden()->assertJsonPath('code', 'BLOCKED');
});

it('keeps the Google account when the session is renewed without a token', function () {
    fakeGoogle();
    $this->postJson('/api/v1/guest/session', googleGuest())->assertCreated();
    $this->postJson('/api/v1/guest/session', googleGuest(['google_id_token' => null]))->assertOk()->assertJsonPath('guest.google_email', 'juan@gmail.com');
});

// ---------------------------------------------------------------- drivers

it('asks a new driver to verify the phone before Google can be used', function () {
    fakeGoogle();

    $this->postJson('/api/v1/driver/google', ['google_id_token' => 'token'])->assertOk()
        ->assertExactJson(['linked' => false, 'phone_required' => false, 'name' => 'Juan Dela Cruz', 'email' => 'juan@gmail.com']);
    expect(User::query()->count())->toBe(0);
});

it('links Google after the SMS code and then signs in with one tap', function () {
    fakeGoogle();
    driverOtp();
    $this->postJson('/api/v1/driver/otp/verify', ['phone' => '09171234567', 'code' => '123456', 'google_id_token' => 'token'])
        ->assertOk()->assertJsonPath('driver.google_email', 'juan@gmail.com')->assertJsonPath('driver.profile.full_name', 'Juan Dela Cruz');

    $res = $this->postJson('/api/v1/driver/google', ['google_id_token' => 'token'])->assertOk()->assertJsonPath('linked', true)->assertJsonPath('driver.phone', '+639171234567');

    $user = User::query()->sole();
    expect($user->tokens()->count())->toBe(1);
    $this->withToken($res->json('token'))->getJson('/api/v1/driver/me')->assertOk();
});

it('never overwrites the name an existing driver registered with', function () {
    fakeGoogle();
    $driver = Driver::factory()->approved()->create(['full_name' => 'Pedro Reyes']);
    driverOtp($driver->user->phone);

    $this->postJson('/api/v1/driver/otp/verify', ['phone' => $driver->user->phone, 'code' => '123456', 'google_id_token' => 'token'])->assertOk();

    expect($driver->fresh()->full_name)->toBe('Pedro Reyes')->and($driver->user->fresh()->google_sub)->toBe('g-100');
});

it('does not let one Google account open two drivers', function () {
    fakeGoogle();
    User::factory()->create(['role' => UserRole::Driver, 'phone' => '+639180000000', 'google_sub' => 'g-100']);
    driverOtp();

    $this->postJson('/api/v1/driver/otp/verify', ['phone' => '09171234567', 'code' => '123456', 'google_id_token' => 'token'])
        ->assertStatus(409)->assertJsonPath('code', 'GOOGLE_IN_USE');
    expect(User::query()->where('phone', '+639171234567')->exists())->toBeFalse();
});

it('refuses disabled drivers', function () {
    fakeGoogle();
    User::factory()->create(['role' => UserRole::Driver, 'phone' => '+639180000000', 'google_sub' => 'g-100', 'is_active' => false]);

    $this->postJson('/api/v1/driver/google', ['google_id_token' => 'token'])->assertForbidden()->assertJsonPath('code', 'ACCOUNT_DISABLED');
});
