<?php

use App\Livewire\Admin\AppUpdates;
use App\Models\AppRelease;
use App\Models\AuditLog;
use App\Models\User;
use App\Support\AppDownloads;
use Illuminate\Http\UploadedFile;
use Illuminate\Support\Facades\Storage;
use Livewire\Livewire;

beforeEach(function () {
    $this->withoutVite();
    Storage::fake('apks');
});

function publishFake(string $app, int $code, string $name, bool $required = true, ?string $notes = null): AppRelease
{
    $package = AppDownloads::APPS[$app]['package'];

    return AppDownloads::publish($app, fakeApk($package, utf16: $app === 'driver', code: $code, name: $name), null, $required, $notes);
}

it('keeps every version and offers only the newest one', function () {
    publishFake('passenger', 1, '1.0.0');
    publishFake('passenger', 2, '1.0.1', notes: 'Faster map');

    expect(AppRelease::query()->where('app', 'passenger')->count())->toBe(2)
        ->and(Storage::disk('apks')->allFiles())->toHaveCount(2)
        ->and(AppDownloads::current('passenger')['version'])->toBe('1.0.1');

    $this->get('/')->assertSee('Version 1.0.1')->assertSee('Faster map')->assertSee(route('download', 'passenger').'?v=2', false);
    $this->get('/download/passenger')->assertOk()->assertDownload('MabiGo-1.0.1.apk')->assertHeader('Cache-Control', 'max-age=0, no-store, private');
    expect(AppRelease::query()->where('version_code', 2)->value('download_count'))->toBe(1);
});

it('refuses an APK that is not newer than the last upload', function () {
    publishFake('driver', 5, '1.2.0');

    expect(fn () => publishFake('driver', 5, '1.2.0'))->toThrow(RuntimeException::class, 'Raise versionCode')
        ->and(fn () => publishFake('driver', 4, '1.1.9'))->toThrow(RuntimeException::class);
});

it('tells the apps the latest and the minimum version', function () {
    publishFake('driver', 3, '1.0.0');
    publishFake('driver', 4, '1.0.1', required: false);

    $this->getJson('/api/v1/config')
        ->assertJsonPath('app_versions.driver.latest_version_code', 4)
        ->assertJsonPath('app_versions.driver.latest_version_name', '1.0.1')
        ->assertJsonPath('app_versions.driver.min_version_code', 3) // 1.0.1 is optional
        ->assertJsonPath('app_versions.driver.download_url', route('download', 'driver').'?v=4')
        ->assertJsonPath('app_versions.passenger', null);
});

it('blocks API calls from an app older than the required version', function () {
    publishFake('passenger', 7, '2.0.0');
    $old = ['X-MabiGo-App' => 'passenger', 'X-MabiGo-Version-Code' => '6'];

    $this->postJson('/api/v1/guest/session', [], $old)
        ->assertStatus(426)->assertJsonPath('code', 'UPDATE_REQUIRED')
        ->assertJsonPath('download_url', route('download', 'passenger').'?v=7');

    // The update check itself and the health check still work.
    $this->getJson('/api/v1/config', $old)->assertOk();
    $this->getJson('/api/v1/health', $old)->assertOk();

    // The current app, and the other app, pass.
    $this->postJson('/api/v1/guest/session', [], ['X-MabiGo-App' => 'passenger', 'X-MabiGo-Version-Code' => '7'])->assertStatus(422);
    $this->postJson('/api/v1/driver/otp/request', [], ['X-MabiGo-App' => 'driver', 'X-MabiGo-Version-Code' => '1'])->assertStatus(422);
});

it('falls back to the previous version when one is withdrawn', function () {
    publishFake('passenger', 1, '1.0.0');
    $bad = publishFake('passenger', 2, '1.0.1');
    $this->actingAs(User::factory()->superAdmin()->create());

    Livewire::test(AppUpdates::class)->call('withdraw', $bad->id);

    expect(AppDownloads::current('passenger')['version'])->toBe('1.0.0')
        ->and(AppDownloads::minRequiredCode('passenger'))->toBe(1)
        ->and(Storage::disk('apks')->exists($bad->path))->toBeTrue(); // kept for tracing

    Livewire::test(AppUpdates::class)->call('restore', $bad->id);
    expect(AppDownloads::current('passenger')['version'])->toBe('1.0.1');
});

it('lets an admin upload a new version and download old ones', function () {
    $this->actingAs(User::factory()->superAdmin()->create());
    $file = UploadedFile::fake()->createWithContent('app-driver-release.apk', file_get_contents(fakeApk('ph.mabinay.mabigo.driver', code: 9, name: '1.4.0')));

    Livewire::test(AppUpdates::class)
        ->set('app', 'driver')
        ->set('apk', $file)
        ->set('notes', 'New offer sound')
        ->set('required', true)
        ->call('upload')
        ->assertHasNoErrors()
        ->assertSee('1.4.0');

    $release = AppRelease::query()->sole();
    expect($release->version_code)->toBe(9)
        ->and($release->is_required)->toBeTrue()
        ->and($release->notes)->toBe('New offer sound')
        ->and(AuditLog::query()->where('action', 'apk.published')->exists())->toBeTrue();

    Livewire::test(AppUpdates::class)->call('download', $release->id)->assertFileDownloaded('MabiGo-Driver-1.4.0.apk');
});

it('shows the admin why an upload was refused', function () {
    $this->actingAs(User::factory()->superAdmin()->create());
    $debug = UploadedFile::fake()->createWithContent('app.apk', file_get_contents(fakeApk('ph.mabinay.mabigo', signature: 'APK Sig Block 42 CN=Android Debug')));

    Livewire::test(AppUpdates::class)->set('app', 'passenger')->set('apk', $debug)->call('upload')->assertHasErrors('apk');
    expect(AppRelease::query()->count())->toBe(0);
});
