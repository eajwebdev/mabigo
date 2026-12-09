<?php

use App\Models\AuditLog;
use App\Models\FareMatrix;
use App\Support\AppDownloads;
use App\Support\Settings;
use Illuminate\Support\Facades\Storage;

/** A minimal APK look-alike: manifest + code + the build's version info in a zip, plus the signature marker. */
function fakeApk(string $package, string $dex = 'https://api.mabigo.test/api/v1/', string $signature = 'APK Sig Block 42', bool $utf16 = true, int $code = 1, string $name = '1.0.0', bool $info = true): string
{
    $path = tempnam(sys_get_temp_dir(), 'apk');
    $zip = new ZipArchive;
    $zip->open($path, ZipArchive::OVERWRITE);
    $zip->addFromString('AndroidManifest.xml', 'x'.($utf16 ? mb_convert_encoding($package, 'UTF-16LE', 'UTF-8') : $package));
    $zip->addFromString('classes.dex', $dex);
    if ($info) {
        $zip->addFromString(AppDownloads::RELEASE_INFO, json_encode(['application_id' => $package, 'version_code' => $code, 'version_name' => $name]));
    }
    $zip->setArchiveComment($signature);
    $zip->close();

    return $path;
}

beforeEach(function () {
    $this->withoutVite();
    Storage::fake('apks');
});

it('explains the app and carries the EAJ credit', function () {
    $this->get('/')->assertOk()
        ->assertSee('What MabiGo does')
        ->assertSee('For passengers')->assertSee('For drivers')->assertSee('For the LGU of Mabinay')
        ->assertSee('href="https://www.facebook.com/eajwebdev"', false)
        ->assertSee('rel="noopener"', false);
});

it('offers no download until a real APK is published', function () {
    $this->get('/')->assertOk()->assertSee('Not yet available for download')->assertDontSee(route('download', 'passenger'), false);
    $this->get('/download/passenger')->assertRedirect(route('home').'#download');
    $this->get('/download/other')->assertNotFound();
});

it('publishes and serves both apps', function (string $app, string $package, string $filename) {
    $apk = fakeApk($package);

    $this->artisan('mabigo:publish-apk', ['app' => $app, 'file' => $apk, 'version' => '1.0.0'])->assertSuccessful();

    $this->get('/')->assertSee(route('download', $app), false)->assertSee('Version 1.0.0')->assertSee(hash_file('sha256', $apk));

    $response = $this->get("/download/{$app}")->assertOk()->assertDownload($filename)
        ->assertHeader('Content-Type', 'application/vnd.android.package-archive');
    expect($response->streamedContent())->toBe(file_get_contents($apk))
        ->and(AuditLog::query()->where('action', 'apk.published')->sole()->changes['app'])->toBe($app);
})->with([
    ['passenger', 'ph.mabinay.mabigo', 'MabiGo-1.0.0.apk'],
    ['driver', 'ph.mabinay.mabigo.driver', 'MabiGo-Driver-1.0.0.apk'],
]);

it('refuses APKs that would not work on a resident phone', function (string $app, Closure $apk) {
    $this->artisan('mabigo:publish-apk', ['app' => $app, 'file' => $apk(), 'version' => '1.0.0'])->assertFailed();
    expect(AppDownloads::current($app))->toBeNull();
})->with([
    'debug key' => ['passenger', fn () => fakeApk('ph.mabinay.mabigo', signature: 'APK Sig Block 42 CN=Android Debug')],
    'unsigned' => ['passenger', fn () => fakeApk('ph.mabinay.mabigo', signature: 'none')],
    'placeholder server' => ['passenger', fn () => fakeApk('ph.mabinay.mabigo', 'https://api.mabigo.example/api/v1/')],
    'emulator server' => ['driver', fn () => fakeApk('ph.mabinay.mabigo.driver', 'http://10.0.2.2:8000')],
    'driver app as passenger' => ['passenger', fn () => fakeApk('ph.mabinay.mabigo.driver')],
    'passenger app as driver' => ['driver', fn () => fakeApk('ph.mabinay.mabigo', utf16: false)],
    'another app' => ['passenger', fn () => fakeApk('com.example.other')],
    'built without version info' => ['passenger', fn () => fakeApk('ph.mabinay.mabigo', info: false)],
    'not an apk' => ['passenger', fn () => tap(tempnam(sys_get_temp_dir(), 'x'), fn ($p) => file_put_contents($p, 'hello'))],
]);

it('rejects odd versions and only checks with --check', function () {
    $apk = fakeApk('ph.mabinay.mabigo');
    $this->artisan('mabigo:publish-apk', ['app' => 'passenger', 'file' => $apk, 'version' => '../evil'])->assertFailed();
    $this->artisan('mabigo:publish-apk', ['app' => 'passenger', 'file' => $apk, 'version' => '1.0.0', '--check' => true])->assertSuccessful();
    expect(AppDownloads::current('passenger'))->toBeNull();
});

it('never shows placeholder fares or the placeholder hotline', function () {
    FareMatrix::query()->create(['vehicle_type' => 'pedicab', 'base_fare' => 10, 'per_km' => 5, 'minimum_fare' => 10, 'effective_from' => '2026-01-01', 'ordinance_no' => 'TODO']);
    $this->get('/')->assertOk()->assertDontSee('TODO')->assertDontSee('Official fares')->assertDontSee('LGU hotline');

    FareMatrix::query()->create(['vehicle_type' => 'pedicab', 'base_fare' => 12, 'per_km' => 6, 'minimum_fare' => 12, 'effective_from' => '2026-02-01', 'ordinance_no' => 'MO-2026-01']);
    Settings::set('lgu_hotline', '0917 000 1111');
    $this->get('/')->assertSee('Official fares')->assertSee('MO-2026-01')->assertSee('tel:09170001111', false);
});

it('keeps the draft notice on legal pages until the LGU approves them', function () {
    $this->get('/privacy')->assertSee('Draft for review')->assertSee('to be provided by the LGU');

    Settings::set('legal_approved', true);
    Settings::set('dpo_contact', 'Mabinay DPO, dpo@example.com');
    $this->get('/privacy')->assertDontSee('Draft for review')->assertSee('Mabinay DPO, dpo@example.com');
});
