<?php

namespace App\Console\Commands;

use App\Models\AuditLog;
use App\Support\AppDownloads;
use Illuminate\Console\Command;
use RuntimeException;

/**
 * Put a release APK on the landing page (same as Admin > App Updates). The version is read
 * from the APK; typing it is optional and only double-checks it. Older versions stay stored.
 *   php artisan mabigo:publish-apk passenger /tmp/app-passenger-release.apk 1.0.0
 *   php artisan mabigo:publish-apk driver    /tmp/app-driver-release.apk --notes="Faster map" --optional
 */
class PublishApk extends Command
{
    protected $signature = 'mabigo:publish-apk {app : passenger or driver} {file : path to the release APK} {version? : optional, e.g. 1.0.0; must match the APK} {--notes= : what is new} {--optional : older apps may keep working (default: they must update)} {--check : only check the file}';

    protected $description = 'Check a release APK and publish it on the download page';

    public function handle(): int
    {
        [$app, $file, $version] = [$this->argument('app'), $this->argument('file'), $this->argument('version')];

        if ($version !== null && ! preg_match('/^\d+(\.\d+){1,3}$/', $version)) {
            $this->error('The version must look like 1.0.0');

            return self::FAILURE;
        }

        $problems = AppDownloads::problems($app, $file);
        if ($problems !== []) {
            $this->error('This APK cannot be published:');
            foreach ($problems as $problem) {
                $this->line("  - {$problem}");
            }

            return self::FAILURE;
        }

        if ($this->option('check')) {
            $this->info('The APK passed every check. Nothing was published.');

            return self::SUCCESS;
        }

        try {
            $release = AppDownloads::publish($app, $file, $version, ! $this->option('optional'), $this->option('notes'));
        } catch (RuntimeException $e) {
            $this->error($e->getMessage());

            return self::FAILURE;
        }

        AuditLog::record('apk.published', $release, ['app' => $app, 'version' => $release->version_name, 'version_code' => $release->version_code, 'required' => $release->is_required, 'sha256' => $release->sha256]);
        $this->info(AppDownloads::APPS[$app]['name']." {$release->version_name} (code {$release->version_code}) is now on the download page.");
        $this->line($release->is_required ? 'Older apps must update before they can be used.' : 'Older apps are offered the update but keep working.');
        $this->line('SHA-256: '.$release->sha256);

        return self::SUCCESS;
    }
}
