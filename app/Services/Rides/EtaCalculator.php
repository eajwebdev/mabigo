<?php

namespace App\Services\Rides;

use App\Enums\RideStatus;
use App\Models\Driver;
use App\Models\DriverLocation;
use App\Models\Ride;
use App\Support\Geo\Point;

/**
 * ETA (Prompt 09): road distance (straight line × 1.4) / speed, where speed is
 * the driver's average over the last 60 s, at least 15 km/h (habal-habal)
 * or 8 km/h (pedicab). Shown as "about N min".
 */
class EtaCalculator
{
    public function minutes(Ride $ride, ?Driver $driver = null): ?int
    {
        $driver ??= $ride->driver;

        if ($driver === null || $driver->location === null || $driver->location->isZero()) {
            return null;
        }

        $target = match ($ride->status) {
            RideStatus::Accepted => $ride->pickup,
            RideStatus::OnTrip => $ride->dropoff,
            RideStatus::Arrived => null,
            default => null,
        };

        if ($target === null) {
            return $ride->status === RideStatus::Arrived ? 0 : null;
        }

        $km = $driver->location->distanceTo($target) / 1000 * (float) config('mabigo.dispatch.road_factor', 1.4);
        $kmh = max($this->recentSpeedKmh($driver), $ride->vehicle_type->minEtaSpeedKmh());

        return max(1, (int) ceil($km / $kmh * 60));
    }

    public function recentSpeedKmh(Driver $driver): float
    {
        $avg = DriverLocation::query()
            ->where('driver_id', $driver->id)
            ->where('recorded_at', '>=', now()->subSeconds(60))
            ->whereNotNull('speed')
            ->avg('speed');

        return $avg ? (float) $avg * 3.6 : 0.0;
    }

    public static function forPoint(Point $from, Point $to, float $kmh): int
    {
        $km = $from->distanceTo($to) / 1000 * (float) config('mabigo.dispatch.road_factor', 1.4);

        return max(1, (int) ceil($km / max($kmh, 1) * 60));
    }
}
