<?php

use App\Enums\DocumentStatus;
use App\Enums\DocumentType;
use App\Enums\DriverStatus;
use App\Events\DriverSubmitted;
use App\Models\Barangay;
use App\Models\Driver;
use App\Models\DriverDocument;
use App\Models\DriverStatusLog;
use App\Models\User;
use App\Notifications\DriverSubmittedNotification;
use App\Support\Settings;
use Illuminate\Http\UploadedFile;
use Illuminate\Support\Facades\Event;
use Illuminate\Support\Facades\Notification;
use Illuminate\Support\Facades\Storage;
use Laravel\Sanctum\Sanctum;

beforeEach(function () {
    Storage::fake('documents');
    Storage::fake('public');
});

function actingAsDriver(?Driver $driver = null): Driver
{
    $driver ??= Driver::factory()->draft()->create([
        'full_name' => null, 'birthdate' => null, 'license_no' => null, 'license_expires_at' => null,
        'consent_tracking_at' => null, 'consent_privacy_at' => null,
    ]);
    Sanctum::actingAs($driver->user, ['driver']);

    return $driver;
}

function completeProfile(array $overrides = []): array
{
    return array_merge([
        'full_name' => 'Pedro Santos',
        'birthdate' => now()->subYears(30)->toDateString(),
        'barangay_id' => Barangay::factory()->create()->id,
        'address' => 'Purok 3, Poblacion',
        'emergency_contact_name' => 'Ana Santos',
        'emergency_contact_phone' => '09181234567',
        'vehicle_type' => 'habal_habal',
        'plate_no' => '123 abc',
        'vehicle_make' => 'Honda TMX',
        'vehicle_color' => 'Red',
        'license_no' => 'g01-23-456789',
        'license_expires_at' => now()->addYears(2)->toDateString(),
        'consent_tracking' => true,
        'consent_privacy' => true,
    ], $overrides);
}

function uploadAll(Driver $driver, array $types): void
{
    foreach ($types as $type) {
        test()->post('/api/v1/driver/documents', [
            'type' => $type->value,
            'file' => UploadedFile::fake()->image($type->value.'.jpg', 1200, 800),
        ], ['Accept' => 'application/json'])->assertCreated();
    }
}

it('saves the profile step by step and uppercases plate and license', function () {
    $driver = actingAsDriver();

    $this->postJson('/api/v1/driver/profile', ['full_name' => 'Pedro Santos'])->assertOk()->assertJsonPath('data.profile.full_name', 'Pedro Santos');
    $this->postJson('/api/v1/driver/profile', ['plate_no' => '123 abc', 'license_no' => 'g01-23-456789'])
        ->assertOk()
        ->assertJsonPath('data.vehicle.plate_no', '123 ABC')
        ->assertJsonPath('data.license.license_no', 'G01-23-456789');

    expect($driver->fresh()->full_name)->toBe('Pedro Santos');
});

it('rejects drivers under 18', function () {
    actingAsDriver();

    $this->postJson('/api/v1/driver/profile', ['birthdate' => now()->subYears(17)->toDateString()])
        ->assertStatus(422)
        ->assertJsonValidationErrors(['birthdate' => 'at least 18']);
});

it('rejects an expired license', function () {
    actingAsDriver();

    $this->postJson('/api/v1/driver/profile', ['license_expires_at' => now()->subDay()->toDateString()])
        ->assertStatus(422)
        ->assertJsonValidationErrors('license_expires_at');
});

it('requires both consents to be true', function () {
    actingAsDriver();

    $this->postJson('/api/v1/driver/profile', ['consent_tracking' => false])
        ->assertStatus(422)
        ->assertJsonValidationErrors('consent_tracking');
});

it('converts uploads to a resized JPG on the private documents disk', function () {
    $driver = actingAsDriver();

    $this->post('/api/v1/driver/documents', [
        'type' => 'license_front',
        'file' => UploadedFile::fake()->image('license.png', 3200, 2000),
    ], ['Accept' => 'application/json'])
        ->assertCreated()
        ->assertJsonPath('document.type', 'license_front')
        ->assertJsonPath('document.status', 'pending')
        ->assertJsonMissingPath('document.path');

    $doc = DriverDocument::query()->sole();
    expect($doc->path)->toStartWith("drivers/{$driver->id}/license_front-")->toEndWith('.jpg');

    $bytes = Storage::disk('documents')->get($doc->path);
    [$w, $h, $type] = getimagesizefromstring($bytes);
    expect($type)->toBe(IMAGETYPE_JPEG)
        ->and(max($w, $h))->toBe(1600)
        ->and(str_contains($bytes, 'Exif'))->toBeFalse();

    Storage::disk('public')->assertMissing($doc->path);
});

it('rejects files that are too big or not photos', function () {
    actingAsDriver();

    $this->post('/api/v1/driver/documents', ['type' => 'license_back', 'file' => UploadedFile::fake()->create('l.jpg', 9000, 'image/jpeg')], ['Accept' => 'application/json'])
        ->assertStatus(422)->assertJsonValidationErrors('file');
    $this->post('/api/v1/driver/documents', ['type' => 'license_back', 'file' => UploadedFile::fake()->create('l.pdf', 100, 'application/pdf')], ['Accept' => 'application/json'])
        ->assertStatus(422)->assertJsonValidationErrors('file');
});

it('keeps one document per type and replaces the old file', function () {
    actingAsDriver();

    $this->post('/api/v1/driver/documents', ['type' => 'license_back', 'file' => UploadedFile::fake()->image('a.jpg')], ['Accept' => 'application/json'])->assertCreated();
    $first = DriverDocument::query()->sole()->path;
    $this->post('/api/v1/driver/documents', ['type' => 'license_back', 'file' => UploadedFile::fake()->image('b.jpg')], ['Accept' => 'application/json'])->assertCreated();

    expect(DriverDocument::query()->count())->toBe(1);
    Storage::disk('documents')->assertMissing($first);
    Storage::disk('documents')->assertExists(DriverDocument::query()->sole()->path);
});

it('blocks submit while a required document is missing', function () {
    $driver = actingAsDriver();
    $this->postJson('/api/v1/driver/profile', completeProfile())->assertOk();
    uploadAll($driver, array_filter(DocumentType::requiredFor($driver->fresh()->vehicle_type, false), fn ($t) => $t !== DocumentType::OrCr));

    $res = $this->postJson('/api/v1/driver/submit')
        ->assertStatus(422)
        ->assertJsonPath('code', 'PROFILE_INCOMPLETE');

    expect($res->json('errors')['documents.or_cr'])->toBe(['Please upload: OR/CR.'])
        ->and($res->json('errors'))->toHaveCount(1)
        ->and($driver->fresh()->status)->toBe(DriverStatus::Draft);
});

it('submits a complete registration for approval and alerts admins', function () {
    Event::fake([DriverSubmitted::class]);
    Notification::fake();
    $admin = User::factory()->admin()->create();

    $driver = actingAsDriver();
    $this->postJson('/api/v1/driver/profile', completeProfile())->assertOk();
    uploadAll($driver, DocumentType::requiredFor($driver->fresh()->vehicle_type, false));

    $this->postJson('/api/v1/driver/submit')
        ->assertOk()
        ->assertJsonPath('data.status', 'pending')
        ->assertJsonPath('data.can_go_online', false);

    expect(DriverStatusLog::query()->where('driver_id', $driver->id)->where('to_status', 'pending')->exists())->toBeTrue();
    Notification::assertSentTo($admin, DriverSubmittedNotification::class);
    Event::assertDispatched(DriverSubmitted::class, fn ($e) => $e->driver->is($driver));
});

it('requires the LGU permit only when the setting is on', function () {
    Settings::set('require_lgu_permit', true);
    $driver = actingAsDriver();
    $this->postJson('/api/v1/driver/profile', completeProfile())->assertOk();
    uploadAll($driver, DocumentType::requiredFor($driver->fresh()->vehicle_type, false));

    $this->postJson('/api/v1/driver/submit')
        ->assertStatus(422)
        ->assertJsonValidationErrors(['lgu_permit_no', 'documents.lgu_permit']);
});

it('shows rejected documents with reasons on /driver/me', function () {
    $driver = Driver::factory()->create(['status' => DriverStatus::Resubmit]);
    DriverDocument::factory()->for($driver)->type(DocumentType::LicenseBack)->rejected('blurry')->create();
    actingAsDriver($driver);

    $this->getJson('/api/v1/driver/me')
        ->assertOk()
        ->assertJsonPath('data.status', 'resubmit')
        ->assertJsonPath('data.rejected_documents', ['license_back'])
        ->assertJsonPath('data.documents.0.reject_reason', 'blurry');
});

it('does not let a pending driver go online', function () {
    actingAsDriver(Driver::factory()->pending()->create());

    $this->postJson('/api/v1/driver/online')->assertForbidden()->assertJsonPath('code', 'NOT_APPROVED');
});

it('tells a suspended driver they are suspended', function () {
    actingAsDriver(Driver::factory()->suspended('Expired license')->create());

    $this->postJson('/api/v1/driver/online')->assertForbidden()->assertJsonPath('code', 'SUSPENDED');
});

it('blocks an approved driver with an expired license', function () {
    actingAsDriver(Driver::factory()->approved()->expiredLicense()->create());

    $this->postJson('/api/v1/driver/online')->assertForbidden()->assertJsonPath('code', 'LICENSE_EXPIRED');
});

it('lets an approved driver go online and offline', function () {
    $driver = actingAsDriver(Driver::factory()->approved()->create());

    $this->postJson('/api/v1/driver/online', ['lat' => 9.734, 'lng' => 122.926])->assertOk()->assertJsonPath('is_online', true);
    expect($driver->fresh()->is_online)->toBeTrue()
        ->and($driver->fresh()->location->lat)->toEqualWithDelta(9.734, 1e-6);

    $this->postJson('/api/v1/driver/offline')->assertOk();
    expect($driver->fresh()->is_online)->toBeFalse();
});

it('sends an approved driver back to pending and offline after editing the license', function () {
    $driver = actingAsDriver(Driver::factory()->approved()->online()->create());

    $this->postJson('/api/v1/driver/profile', ['license_no' => 'N99-99-999999'])->assertOk()->assertJsonPath('data.status', 'pending');

    $driver->refresh();
    expect($driver->status)->toBe(DriverStatus::Pending)
        ->and($driver->is_online)->toBeFalse()
        ->and(DriverStatusLog::query()->where('driver_id', $driver->id)->latest('id')->first()->to_status)->toBe('pending');
});

it('sends an approved driver back to pending after a new license photo', function () {
    $driver = actingAsDriver(Driver::factory()->approved()->online()->create());

    $this->post('/api/v1/driver/documents', ['type' => 'license_front', 'file' => UploadedFile::fake()->image('new.jpg')], ['Accept' => 'application/json'])->assertCreated();

    expect($driver->fresh()->status)->toBe(DriverStatus::Pending)
        ->and($driver->fresh()->is_online)->toBeFalse();
});

it('keeps an approved driver approved when only the color changes', function () {
    $driver = actingAsDriver(Driver::factory()->approved()->create());

    $this->postJson('/api/v1/driver/profile', ['vehicle_color' => 'Blue'])->assertOk()->assertJsonPath('data.status', 'approved');
});

it('moves a driver suspended for an expired license back to review after a new license', function () {
    $driver = actingAsDriver(Driver::factory()->suspended('License expired')->expiredLicense()->create());

    $this->postJson('/api/v1/driver/profile', ['license_expires_at' => now()->addYears(3)->toDateString()])
        ->assertOk()
        ->assertJsonPath('data.status', 'pending');
});

it('lets a driver resubmit after re-uploading the rejected photo', function () {
    $driver = Driver::factory()->create(['status' => DriverStatus::Resubmit, 'vehicle_type' => 'pedicab', 'body_no' => 'PC-1', 'plate_no' => null, 'barangay_id' => Barangay::factory()->create()->id]);
    foreach (DocumentType::requiredFor($driver->vehicle_type, false) as $type) {
        DriverDocument::factory()->for($driver)->type($type)->state(['status' => $type === DocumentType::LicenseBack ? DocumentStatus::Rejected : DocumentStatus::Accepted, 'reject_reason' => $type === DocumentType::LicenseBack ? 'blurry' : null])->create();
    }
    actingAsDriver($driver);

    $this->postJson('/api/v1/driver/submit')->assertStatus(422)->assertJsonValidationErrors(['documents.license_back' => 'Please re-upload']);

    $this->post('/api/v1/driver/documents', ['type' => 'license_back', 'file' => UploadedFile::fake()->image('b.jpg')], ['Accept' => 'application/json'])->assertCreated();
    $this->postJson('/api/v1/driver/submit')->assertOk()->assertJsonPath('data.status', 'pending');
});

it('never exposes document files through a public URL', function () {
    Storage::fake('documents');
    $driver = actingAsDriver();
    $this->post('/api/v1/driver/documents', ['type' => 'selfie_with_license', 'file' => UploadedFile::fake()->image('s.jpg')], ['Accept' => 'application/json'])->assertCreated();
    $path = DriverDocument::query()->sole()->path;

    $this->get('/storage/'.$path)->assertNotFound();
    $this->get('/'.$path)->assertNotFound();
    $this->get('/admin/documents/'.$path)->assertRedirect('/admin/login'); // drivers never reach the admin document route
    expect($this->getJson('/api/v1/driver/me')->getContent())->not->toContain($path);
});
