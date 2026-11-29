<?php

namespace App\Console\Commands;

use App\Models\AuditLog;
use App\Support\AppDownloads;
use Illuminate\Console\Command;
use RuntimeException;

/**
 * Put a release APK on the landing page:
 *   php artisan mabigo:publish-apk passenger /tmp/app-passenger-release.apk 1.0.0
 *   php artisan mabigo:publish-apk driver    /tmp/app-driver-release.apk    1.0.0
 */
class PublishApk extends Command
{
    protected $signature = 'mabigo:publish-apk {app : passenger or driver} {file : path to the release APK} {version : e.g. 1.0.0} {--check : only check the file}';

    protected $description = 'Check a release APK and publish it on the download page';

    public function handle(): int
    {
        [$app, $file, $version] = [$this->argument('app'), $this->argument('file'), $this->argument('version')];

        if (! preg_match('/^\d+(\.\d+){1,3}$/', $version)) {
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
            $meta = AppDownloads::publish($app, $file, $version);
        } catch (RuntimeException $e) {
            $this->error($e->getMessage());

            return self::FAILURE;
        }

        AuditLog::record('apk.published', null, ['app' => $app, 'version' => $version, 'sha256' => $meta['sha256']]);
        $this->info(AppDownloads::APPS[$app]['name']." {$version} is now on the download page.");
        $this->line('SHA-256: '.$meta['sha256']);

        return self::SUCCESS;
    }
}
