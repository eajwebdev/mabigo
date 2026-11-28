<?php

namespace App\Console\Commands;

use App\Events\DriverWentOffline;
use App\Models\Driver;
use App\Models\User;
use App\Notifications\DriverStaleNotification;
use App\Services\Notify;
use App\Support\Realtime;
use Illuminate\Console\Command;
use Illuminate\Support\Facades\Notification;

/**
 * Every minute (Prompt 05): drivers marked online but silent for 3 minutes
 * go offline; if they had an active ride, admins are alerted.
 */
class MarkStaleDrivers extends Command
{
    public const STALE_MINUTES = 3;

    protected $signature = 'mabigo:stale-drivers';

    protected $description = 'Set drivers offline when they stop sending locations';

    public function handle(): int
    {
        $cutoff = now()->subMinutes(self::STALE_MINUTES);
        $count = 0;

        Driver::query()->with('user')
            ->where('is_online', true)
            ->where(fn ($q) => $q->where('location_at', '<', $cutoff)
                ->orWhere(fn ($q) => $q->whereNull('location_at')->where('updated_at', '<', $cutoff)))
            ->each(function (Driver $driver) use (&$count) {
                $driver->forceFill(['is_online' => false])->save();
                Realtime::send(new DriverWentOffline($driver, 'stale'));
                Notify::pushToDriver($driver, 'WentOffline', ['reason' => 'no_location'], 'You are offline', 'MabiGo did not receive your location for 3 minutes.');

                if ($driver->on_ride) {
                    $admins = User::query()->admins()->where('is_active', true)->get();
                    if ($admins->isNotEmpty()) {
                        Notification::send($admins, new DriverStaleNotification($driver, $driver->activeRide()?->id));
                    }
                }

                $count++;
            });

        if ($count) {
            $this->info("Set {$count} silent driver(s) offline.");
        }

        return self::SUCCESS;
    }
}
