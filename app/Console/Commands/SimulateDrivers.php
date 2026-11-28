<?php

namespace App\Console\Commands;

use App\Enums\DriverStatus;
use App\Enums\UserRole;
use App\Enums\VehicleType;
use App\Models\Barangay;
use App\Models\Driver;
use App\Models\User;
use App\Services\LocationIngestService;
use App\Support\Geo\Point;
use Illuminate\Console\Command;
use Illuminate\Support\Collection;

/**
 * Moves fake approved drivers around Mabinay for testing the Live Map
 * and Driver History (Prompt 04). Never run in production.
 *
 *   php artisan mabigo:simulate-drivers                 # 10 drivers, forever
 *   php artisan mabigo:simulate-drivers --duration=120  # 2 minutes
 *   php artisan mabigo:simulate-drivers --stop          # set them offline
 */
class SimulateDrivers extends Command
{
    protected $signature = 'mabigo:simulate-drivers
        {--count=10 : Number of simulated drivers}
        {--interval=3 : Seconds between GPS points}
        {--duration=0 : Stop after N seconds (0 = until Ctrl+C)}
        {--ticks=0 : Stop after N ticks (for tests)}
        {--stop : Set all simulated drivers offline and exit}';

    protected $description = 'Simulate online drivers moving around Mabinay (development only)';

    private const CENTER = [9.7340, 122.9260];

    private const MAX_KM = 6.0;

    public function handle(LocationIngestService $ingest): int
    {
        if (app()->isProduction()) {
            $this->error('Refusing to simulate drivers in production.');

            return self::FAILURE;
        }

        if ($this->option('stop')) {
            $n = Driver::query()->whereHas('user', fn ($q) => $q->where('phone', 'like', '+63900000%'))->update(['is_online' => false]);
            $this->info("Set {$n} simulated drivers offline.");

            return self::SUCCESS;
        }

        $count = max(1, (int) $this->option('count'));
        $interval = max(1, (int) $this->option('interval'));
        $drivers = $this->drivers($count);
        $state = $drivers->mapWithKeys(fn (Driver $d) => [$d->id => [
            'heading' => random_int(0, 359),
            'pos' => $d->location->isZero() ? $this->randomStart() : $d->location,
        ]])->all();

        $this->info("Simulating {$count} drivers every {$interval}s. Open /admin/live-map. Ctrl+C to stop (then run with --stop).");

        $started = time();
        $tick = 0;
        $maxTicks = (int) $this->option('ticks');
        $duration = (int) $this->option('duration');

        while (true) {
            $tick++;
            foreach ($drivers as $driver) {
                $s = &$state[$driver->id];
                $kmh = $driver->vehicle_type === VehicleType::Pedicab ? random_int(6, 12) : random_int(15, 35);
                $s['heading'] = ($s['heading'] + random_int(-25, 25) + 360) % 360;
                $next = $this->move($s['pos'], $s['heading'], $kmh / 3.6 * $interval);

                if ($next->distanceTo(Point::make(...self::CENTER)) > self::MAX_KM * 1000) {
                    $s['heading'] = ($s['heading'] + 180) % 360; // turn back toward town
                    $next = $this->move($s['pos'], $s['heading'], $kmh / 3.6 * $interval);
                }

                $s['pos'] = $next;
                $driver->refresh();
                $ingest->ingest($driver, [[
                    'lat' => $next->lat,
                    'lng' => $next->lng,
                    'accuracy' => random_int(4, 15),
                    'speed' => round($kmh / 3.6, 2),
                    'bearing' => $s['heading'],
                    'recorded_at' => now()->toIso8601String(),
                ]]);
                unset($s);
            }

            $this->line(sprintf('[%s] tick %d: moved %d drivers', now()->format('H:i:s'), $tick, $drivers->count()));

            if (($maxTicks && $tick >= $maxTicks) || ($duration && time() - $started >= $duration)) {
                break;
            }

            sleep($interval);
        }

        return self::SUCCESS;
    }

    /** @return Collection<int, Driver> */
    private function drivers(int $count)
    {
        $barangays = Barangay::query()->pluck('id');
        $list = collect();

        for ($i = 1; $i <= $count; $i++) {
            $phone = sprintf('+63900000%04d', $i);
            $user = User::query()->firstOrCreate(['phone' => $phone], [
                'role' => UserRole::Driver,
                'name' => sprintf('SIM Driver %02d', $i),
                'phone_verified_at' => now(),
                'is_active' => true,
            ]);
            $type = $i % 3 === 0 ? VehicleType::Pedicab : VehicleType::HabalHabal;

            $driver = Driver::query()->firstOrNew(['user_id' => $user->id]);
            $driver->fill([
                'status' => DriverStatus::Approved,
                'full_name' => sprintf('SIM Driver %02d', $i),
                'birthdate' => '1990-01-01',
                'barangay_id' => $barangays->isNotEmpty() ? $barangays->random() : null,
                'vehicle_type' => $type,
                'plate_no' => $type === VehicleType::HabalHabal ? sprintf('SIM%03d', $i) : null,
                'body_no' => $type === VehicleType::Pedicab ? sprintf('PC-S%02d', $i) : null,
                'license_no' => sprintf('SIM-00-%06d', $i),
                'license_expires_at' => now()->addYears(2)->toDateString(),
                'consent_tracking_at' => $driver->consent_tracking_at ?? now(),
                'consent_privacy_at' => $driver->consent_privacy_at ?? now(),
                'approved_at' => $driver->approved_at ?? now(),
                'is_online' => true,
            ]);
            $driver->location ??= Point::zero();
            $driver->save();

            $list->push($driver);
        }

        return $list;
    }

    private function randomStart(): Point
    {
        return Point::make(self::CENTER[0] + mt_rand(-200, 200) / 10000, self::CENTER[1] + mt_rand(-200, 200) / 10000);
    }

    private function move(Point $from, float $bearingDeg, float $meters): Point
    {
        $r = 6371000;
        $b = deg2rad($bearingDeg);
        $lat1 = deg2rad($from->lat);
        $lng1 = deg2rad($from->lng);
        $lat2 = asin(sin($lat1) * cos($meters / $r) + cos($lat1) * sin($meters / $r) * cos($b));
        $lng2 = $lng1 + atan2(sin($b) * sin($meters / $r) * cos($lat1), cos($meters / $r) - sin($lat1) * sin($lat2));

        return Point::make(rad2deg($lat2), rad2deg($lng2));
    }
}
