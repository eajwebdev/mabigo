<?php

namespace App\Console\Commands;

use App\Enums\VehicleType;
use App\Models\AuditLog;
use App\Models\FareMatrix;
use App\Models\User;
use App\Support\AppDownloads;
use App\Support\Heartbeat;
use App\Support\Settings;
use Illuminate\Console\Command;
use Illuminate\Support\Facades\Storage;
use Throwable;

/**
 * Is this server ready for real passengers in Mabinay? Run it on the
 * production server before the pilot and before every public release.
 * Exit code 1 while anything is blocking.
 */
class Preflight extends Command
{
    protected $signature = 'mabigo:preflight';

    protected $description = 'Check that this server is ready for real passengers and drivers';

    public function handle(): int
    {
        $blocking = 0;
        $warnings = 0;

        foreach ($this->checks() as $group => $checks) {
            $this->newLine();
            $this->line("<options=bold>{$group}</>");

            foreach ($checks as [$label, $check, $fix, $required]) {
                try {
                    $ok = (bool) $check();
                } catch (Throwable) {
                    $ok = false;
                }

                if ($ok) {
                    $this->line("  <fg=green>OK</>    {$label}");
                } elseif ($required) {
                    $blocking++;
                    $this->line("  <fg=red>FAIL</>  {$label}: {$fix}");
                } else {
                    $warnings++;
                    $this->line("  <fg=yellow>WARN</>  {$label}: {$fix}");
                }
            }
        }

        $this->newLine();
        if ($blocking > 0) {
            $this->error("NOT READY for the public: {$blocking} blocking, {$warnings} warning(s).");

            return self::FAILURE;
        }

        $this->info("Server settings are ready ({$warnings} warning(s)). Finish the real-phone checks in docs/release/go-live.md too.");

        return self::SUCCESS;
    }

    /** @return array<string, list<array{0: string, 1: callable, 2: string, 3: bool}>> */
    private function checks(): array
    {
        $real = fn (?string $value): bool => ! in_array(trim((string) $value), ['', 'TODO'], true);

        return [
            'Security' => [
                ['Production mode', fn () => app()->isProduction(), 'set APP_ENV=production', true],
                ['Debug off', fn () => ! config('app.debug'), 'set APP_DEBUG=false (debug pages leak secrets)', true],
                ['App key', fn () => $real(config('app.key')), 'run php artisan key:generate', true],
                ['HTTPS address', fn () => str_starts_with((string) config('app.url'), 'https://') && ! str_contains((string) config('app.url'), 'example'), 'set APP_URL to the real https:// domain', true],
                ['Secure session cookie', fn () => config('session.secure') === true, 'set SESSION_SECURE_COOKIE=true', true],
                ['Super admin account', fn () => User::query()->admins()->where('is_active', true)->get()->contains(fn ($u) => $u->isSuperAdmin()), 'set ADMIN_EMAIL / ADMIN_PASSWORD and run db:seed', true],
                ['Admin password removed from .env', fn () => ! $real(config('mabigo.admin.password')), 'clear ADMIN_PASSWORD after seeding', false],
                ['No demo drivers', fn () => ! User::query()->where('phone', 'like', '+63900000%')->orWhere('phone', 'like', '+639880%')->exists(), 'delete the simulated and load-test drivers (+63900000..., +639880...)', true],
            ],
            'Running services' => [
                ['Database', fn () => Heartbeat::checks()['database'], 'check DB_* settings and MySQL', true],
                ['Scheduler', fn () => Heartbeat::isAlive('scheduler'), 'start schedule:work (bookings never widen or expire without it)', true],
                ['Queue worker', fn () => Heartbeat::isAlive('queue'), 'start queue:work (no SMS or push without it)', true],
                ['Realtime (Reverb)', fn () => config('broadcasting.default') === 'reverb' && $real(config('broadcasting.connections.reverb.key')), 'set BROADCAST_CONNECTION=reverb and REVERB_* keys', true],
                ['Realtime over TLS', fn () => config('broadcasting.connections.reverb.options.scheme') === 'https', 'set REVERB_SCHEME=https and REVERB_PORT=443', true],
                ['Storage writable', fn () => Storage::disk(config('mabigo.documents_disk'))->put('.preflight', 'ok') && Storage::disk(config('mabigo.documents_disk'))->delete('.preflight'), 'fix owner/permissions of storage/', true],
            ],
            'Messages and maps' => [
                ['SMS gateway', fn () => config('services.sms.driver') !== 'log' && $real(config('services.sms.api_key')), 'set SMS_DRIVER=semaphore and SMS_API_KEY (drivers cannot register without OTP)', true],
                ['Push notifications (FCM)', fn () => $this->firebaseReady(), 'put the Firebase service-account JSON at FIREBASE_CREDENTIALS', true],
                ['Google Maps in admin', fn () => $real(config('services.google_maps.js_key')), 'set GOOGLE_MAPS_JS_KEY (restricted to the admin domain)', false],
            ],
            'Official LGU data' => [
                ['LGU hotline', fn () => $real(Settings::string('lgu_hotline')), 'Admin > Settings > LGU hotline (used by SOS)', true],
                ['Fare ordinance', fn () => collect(VehicleType::cases())->every(fn ($type) => $real(FareMatrix::current($type)?->ordinance_no)), 'Admin > Fare Matrix: enter the approved fares and ordinance number', true],
                ['Official barangay list', fn () => AuditLog::query()->where('action', 'barangays.imported')->exists(), 'run php artisan mabigo:import-barangays with the LGU list', true],
                ['Data Protection Officer', fn () => $real(Settings::string('dpo_contact')), 'Admin > Settings > Data Protection Officer', true],
                ['Privacy policy approved by the LGU', fn () => Settings::bool('legal_approved'), 'Admin > Settings, after the DPO approves the text (RA 10173)', true],
            ],
            'Apps' => [
                ['MabiGo APK published', fn () => AppDownloads::current('passenger') !== null, 'php artisan mabigo:publish-apk passenger <file> <version>', true],
                ['MabiGo Driver APK published', fn () => AppDownloads::current('driver') !== null, 'php artisan mabigo:publish-apk driver <file> <version>', true],
            ],
        ];
    }

    private function firebaseReady(): bool
    {
        $path = (string) config('firebase.projects.app.credentials', '');

        return $path !== '' && (is_file($path) || is_file(base_path($path)));
    }
}
