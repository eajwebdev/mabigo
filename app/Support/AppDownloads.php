<?php

namespace App\Support;

use Illuminate\Contracts\Filesystem\Filesystem;
use Illuminate\Support\Facades\Storage;
use RuntimeException;

/**
 * APK files offered on the public landing page.
 *
 * Files live on the private `apks` disk (storage/app/apks, shared between
 * deploys) and are only added with `php artisan mabigo:publish-apk`, which
 * refuses builds that cannot work on a resident's phone.
 */
class AppDownloads
{
    /** @var array<string, array{name: string, package: string, file: string}> */
    public const APPS = [
        'passenger' => ['name' => 'MabiGo', 'package' => 'ph.mabinay.mabigo', 'file' => 'MabiGo'],
        'driver' => ['name' => 'MabiGo Driver', 'package' => 'ph.mabinay.mabigo.driver', 'file' => 'MabiGo-Driver'],
    ];

    /** Hosts that only exist in development or placeholder builds. */
    private const PLACEHOLDER_HOSTS = ['mabigo.example', '10.0.2.2'];

    public static function disk(): Filesystem
    {
        return Storage::disk('apks');
    }

    /** @return array{version: string, size: int, sha256: string, published_at: string, path: string, filename: string}|null */
    public static function current(string $app): ?array
    {
        if (! isset(self::APPS[$app]) || ! self::disk()->exists("{$app}.json")) {
            return null;
        }

        $meta = json_decode((string) self::disk()->get("{$app}.json"), true);

        return is_array($meta) && isset($meta['path']) && self::disk()->exists($meta['path']) ? $meta : null;
    }

    /** @return array{version: string, size: int, sha256: string, published_at: string, path: string, filename: string} */
    public static function publish(string $app, string $file, string $version): array
    {
        $problems = self::problems($app, $file);
        if ($problems !== []) {
            throw new RuntimeException(implode(PHP_EOL, $problems));
        }

        $path = "{$app}-{$version}.apk";
        $stream = fopen($file, 'rb');
        $stored = self::disk()->put($path, $stream);
        if (is_resource($stream)) {
            fclose($stream);
        }
        if (! $stored) {
            throw new RuntimeException('Could not copy the APK to the apks disk.');
        }

        $meta = [
            'version' => $version,
            'size' => (int) filesize($file),
            'sha256' => hash_file('sha256', $file),
            'published_at' => now()->toIso8601String(),
            'path' => $path,
            'filename' => self::APPS[$app]['file']."-{$version}.apk",
        ];

        // Written last: the page switches to the new file only when it is complete.
        if (! self::disk()->put("{$app}.json", json_encode($meta, JSON_PRETTY_PRINT))) {
            throw new RuntimeException('Could not save the APK details.');
        }

        return $meta;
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
