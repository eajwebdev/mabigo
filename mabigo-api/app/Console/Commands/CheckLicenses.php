<?php

namespace App\Console\Commands;

use App\Enums\DriverStatus;
use App\Models\Driver;
use App\Services\DriverStatusService;
use App\Services\Notify;
use App\Support\Settings;
use Illuminate\Console\Command;

/**
 * Daily (Brief 3.2): warn drivers 30 and 7 days before their license expires,
 * and auto-suspend on the expiry date until a new license is uploaded and re-approved.
 */
class CheckLicenses extends Command
{
    protected $signature = 'mabigo:license-check';

    protected $description = 'Warn about expiring driver licenses and suspend expired ones';

    public function handle(DriverStatusService $statuses): int
    {
        $warned = 0;
        foreach (Settings::intList('license_warn_days') as $days) {
            $date = today()->addDays($days)->toDateString();

            Driver::query()->with('user')
                ->where('status', DriverStatus::Approved->value)
                ->whereDate('license_expires_at', $date)
                ->each(function (Driver $driver) use ($days, &$warned) {
                    $msg = "MabiGo: Your driver's license expires in {$days} days ({$driver->license_expires_at->format('M j, Y')}). Renew it and upload the new license in the MabiGo Driver app to keep driving.";
                    Notify::sms($driver->user?->phone, $msg);
                    Notify::pushToDriver($driver, 'LicenseExpiring', ['days' => $days, 'expires_at' => $driver->license_expires_at->toDateString()], 'License expiring', "Your license expires in {$days} days.");
                    $warned++;
                });
        }

        $suspended = 0;
        Driver::query()->with('user')
            ->where('status', DriverStatus::Approved->value)
            ->whereDate('license_expires_at', '<=', today()->toDateString())
            ->each(function (Driver $driver) use ($statuses, &$suspended) {
                $statuses->change(
                    $driver,
                    DriverStatus::Suspended,
                    'License expired on '.$driver->license_expires_at->format('M j, Y').'. Upload your new license to be re-approved.',
                );
                $suspended++;
            });

        $this->info("Warned {$warned}, suspended {$suspended}.");

        return self::SUCCESS;
    }
}
