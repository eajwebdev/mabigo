<?php

namespace App\Support;

use App\Models\AppRelease;
use Illuminate\Contracts\Filesystem\Filesystem;
use Illuminate\Support\Facades\Cache;
use Illuminate\Support\Facades\Storage;
use RuntimeException;

/**
 * APK files offered on the public landing page and to the apps' update check.
 *
 * Every published APK is kept (table `app_releases`, files on the private `apks` disk,
 * storage/app/apks, shared between deploys) so old versions can be traced. Admins upload
 * them in Admin > App Updates (or `php artisan mabigo:publish-apk`); builds that cannot
 * work on a resident's phone are refused.
 */
class AppDownloads
{
    /** @var array<string, array{name: string, package: string, file: string}> */
    public const APPS = [
        'passenger' => ['name' => 'MabiGo', 'package' => 'ph.mabinay.mabigo', 'file' => 'MabiGo'],
        'driver' => ['name' => 'MabiGo Driver', 'package' => 'ph.mabinay.mabigo.driver', 'file' => 'MabiGo-Driver'],
    ];

    /** Written into every APK by the Android build (see build-logic ReleaseInfo). */
    public const RELEASE_INFO = 'assets/mabigo-release.json';

    private const CACHE_KEY = 'app_releases.summary';

    /** Hosts that only exist in development or placeholder builds. */
    private const PLACEHOLDER_HOSTS = ['mabigo.example', '10.0.2.2'];

    public static function disk(): Filesystem
    {
        return Storage::disk('apks');
    }

    /**
     * The newest release that is not withdrawn.
     *
     * @return array{id: int, version: string, version_code: int, size: int, sha256: string, published_at: string, path: string, filename: string, notes: ?string}|null
     */
    public static function current(string $app): ?array
    {
        return self::summary()[$app]['latest'] ?? null;
    }

    /** Apps with a lower versionCode must update before they can be used (0 = none required). */
    public static function minRequiredCode(string $app): int
    {
        return self::summary()[$app]['min_required'] ?? 0;
    }

    /**
     * What the apps need for their update check (GET /config).
     *
     * @return array{latest_version_code: int, latest_version_name: string, min_version_code: int, download_url: string, notes: ?string, size: int, published_at: string}|null
     */
    public static function updateInfo(string $app): ?array
    {
        $latest = self::current($app);

        return $latest === null ? null : [
            'latest_version_code' => $latest['version_code'],
            'latest_version_name' => $latest['version'],
            'min_version_code' => self::minRequiredCode($app),
            // ?v= keeps phone browsers and proxies from handing out an older cached file.
            'download_url' => route('download', $app).'?v='.$latest['version_code'],
            'notes' => $latest['notes'],
            'size' => $latest['size'],
            'published_at' => $latest['published_at'],
        ];
    }

    public static function flush(): void
    {
        Cache::forget(self::CACHE_KEY);
    }

    /** @return array<string, array{latest: ?array<string, mixed>, min_required: int}> */
    private static function summary(): array
    {
        return Cache::rememberForever(self::CACHE_KEY, function () {
            $out = [];
            foreach (array_keys(self::APPS) as $app) {
                $live = AppRelease::query()->live()->where('app', $app);
                $latest = (clone $live)->orderByDesc('version_code')->first();
                $out[$app] = [
                    'latest' => $latest && self::disk()->exists($latest->path) ? [
                        'id' => $latest->id,
                        'version' => $latest->version_name,
                        'version_code' => $latest->version_code,
                        'size' => $latest->size,
                        'sha256' => $latest->sha256,
                        'published_at' => $latest->created_at->toIso8601String(),
                        'path' => $latest->path,
                        'filename' => $latest->filename,
                        'notes' => $latest->notes,
                    ] : null,
                    'min_required' => (int) (clone $live)->where('is_required', true)->max('version_code'),
                ];
            }

            return $out;
        });
    }

    /**
     * Version info the Android build wrote into the APK.
     *
     * @return array{application_id: string, version_code: int, version_name: string}|null
     */
    public static function releaseInfo(string $file): ?array
    {
        $zip = new \ZipArchive;
        if (! is_file($file) || $zip->open($file, \ZipArchive::RDONLY) !== true) {
            return null;
        }
        $json = $zip->getFromName(self::RELEASE_INFO);
        $zip->close();

        $info = is_string($json) ? json_decode($json, true) : null;
        if (! is_array($info) || ! is_int($info['version_code'] ?? null) || ! is_string($info['version_name'] ?? null) || ! is_string($info['application_id'] ?? null)) {
            return null;
        }

        return ['application_id' => $info['application_id'], 'version_code' => $info['version_code'], 'version_name' => $info['version_name']];
    }

    /**
     * Check, store and publish an APK. Older versions stay stored for tracing.
     *
     * @param  ?string  $expectedVersion  if given, must match the versionName inside the APK
     */
    public static function publish(string $app, string $file, ?string $expectedVersion = null, bool $required = true, ?string $notes = null, ?int $userId = null): AppRelease
    {
        $problems = self::problems($app, $file);
        if ($problems !== []) {
            throw new RuntimeException(implode(PHP_EOL, $problems));
        }

        $info = self::releaseInfo($file);
        if ($expectedVersion !== null && $expectedVersion !== $info['version_name']) {
            throw new RuntimeException("This APK is version {$info['version_name']}, not {$expectedVersion}.");
        }

        $highest = (int) AppRelease::query()->where('app', $app)->max('version_code');
        if ($info['version_code'] <= $highest) {
            throw new RuntimeException("This APK has versionCode {$info['version_code']}, but version code {$highest} was already published. Raise versionCode (and versionName) in build.gradle.kts, rebuild and upload again.");
        }

        $path = "{$app}-{$info['version_code']}-{$info['version_name']}.apk";
        $stream = fopen($file, 'rb');
        $stored = self::disk()->put($path, $stream);
        if (is_resource($stream)) {
            fclose($stream);
        }
        if (! $stored) {
            throw new RuntimeException('Could not copy the APK to the apks disk.');
        }

        // The row is written last: the site and the apps switch only when the file is complete.
        $release = AppRelease::query()->create([
            'app' => $app,
            'version_code' => $info['version_code'],
            'version_name' => $info['version_name'],
            'path' => $path,
            'filename' => self::APPS[$app]['file']."-{$info['version_name']}.apk",
            'size' => (int) filesize($file),
            'sha256' => hash_file('sha256', $file),
            'notes' => filled($notes) ? trim($notes) : null,
            'is_required' => $required,
            'uploaded_by' => $userId,
        ]);
        self::flush();

        return $release;
    }

    /** @return list<string> reasons this APK must not be given to the public */
    public static function problems(string $app, string $file): array
    {
        if (! isset(self::APPS[$app])) {
            return ["Unknown app [{$app}]. Use: ".implode(', ', array_keys(self::APPS))];
        }

        $zip = new \ZipArchive;
        if (! is_file($file) || $zip->open($file, \ZipArchive::RDONLY) !== true) {
            return ['The file is missing or is not an APK.'];
        }

        $manifest = (string) $zip->getFromName('AndroidManifest.xml');
        $dex = '';
        for ($i = 0; $i < $zip->numFiles; $i++) {
            $name = (string) $zip->getNameIndex($i);
            if (preg_match('/^classes\d*\.dex$/', $name)) {
                $dex .= $zip->getFromIndex($i);
            }
        }
        $zip->close();

        if ($manifest === '' || $dex === '') {
            return ['The file is not an Android app (no manifest or code).'];
        }

        $problems = [];

        // The driver package starts with the passenger package, so test both.
        $isDriver = self::manifestHas($manifest, self::APPS['driver']['package']);
        $isMabiGo = self::manifestHas($manifest, self::APPS['passenger']['package']);
        if (! $isMabiGo || $isDriver !== ($app === 'driver')) {
            $problems[] = 'Wrong app: expected package '.self::APPS[$app]['package'].'.';
        }

        $info = self::releaseInfo($file);
        if ($info === null) {
            $problems[] = 'No version info inside the APK ('.self::RELEASE_INFO.'). Build it with the current mabigo-android project.';
        } elseif ($info['application_id'] !== self::APPS[$app]['package']) {
            $problems[] = 'Wrong app: the APK says '.$info['application_id'].'.';
        }

        $raw = (string) file_get_contents($file);
        if (str_contains($raw, 'Android Debug')) {
            $problems[] = 'Signed with the Android debug key. Build it with your release keystore.';
        } elseif (! str_contains($raw, 'APK Sig Block 42')) {
            $problems[] = 'Not signed (no APK Signature Scheme v2/v3 block).';
        }

        foreach (self::PLACEHOLDER_HOSTS as $host) {
            if (str_contains($dex, $host)) {
                $problems[] = "Contains the placeholder server [{$host}]. Set MABIGO_RELEASE_API_BASE_URL and REVERB_RELEASE_HOST, then rebuild.";
            }
        }

        return $problems;
    }

    /** Binary manifests store strings as UTF-16LE or UTF-8, depending on the build tools. */
    private static function manifestHas(string $manifest, string $value): bool
    {
        return str_contains($manifest, $value) || str_contains($manifest, mb_convert_encoding($value, 'UTF-16LE', 'UTF-8'));
    }
}
