<?php

namespace App\Services;

use App\Events\DriverLocationUpdated;
use App\Models\Driver;
use App\Models\DriverLocation;
use App\Models\Ride;
use App\Models\RideLocation;
use App\Support\DriverLiveState;
use App\Support\Geo\Point;
use App\Support\Realtime;
use Carbon\CarbonImmutable;
use Illuminate\Support\Facades\Cache;
use Illuminate\Support\Facades\DB;

/**
 * Stores a batch of driver GPS points (Brief 3.3, Prompts 05 + 09):
 *  - drops points with accuracy > 100 m, older than 24 h, or implying > 150 km/h
 *  - corrects device clock skew > 2 min using the batch's `sent_at`
 *  - dedupes by recorded_at, keeps order
 *  - updates drivers.location with the newest point
 *  - adds trip breadcrumbs + broadcasts to the ride channel during a ride
 *  - broadcasts to the admin live map at most once per 5 s per driver
 */
class LocationIngestService
{
    public const MAX_POINTS = 100;

    public const MAX_ACCURACY_M = 100;

    public const MAX_AGE_HOURS = 24;

    public const MAX_SPEED_KMH = 150;

    public const MAX_CLOCK_SKEW_SECONDS = 120;

    public const ADMIN_THROTTLE_SECONDS = 5;

    /**
     * @param  list<array{lat: float|string, lng: float|string, accuracy?: float|null, speed?: float|null, bearing?: float|null, recorded_at: string|int|float}>  $points
     * @return array{received: int, stored: int, rejected: int, duplicates: int, clock_adjusted: bool}
     */
    public function ingest(Driver $driver, array $points, string|int|float|null $sentAt = null): array
    {
        $now = CarbonImmutable::now();
        $received = count($points);

        $offset = $this->clockOffsetSeconds($sentAt, $now);
        $parsed = [];
        $rejected = 0;

        foreach (array_slice($points, 0, self::MAX_POINTS) as $raw) {
            $point = $this->parse($raw, $offset);

            if ($point === null
                || ($point['accuracy'] !== null && $point['accuracy'] > self::MAX_ACCURACY_M)
                || $point['recorded_at']->lt($now->subHours(self::MAX_AGE_HOURS))
                || $point['recorded_at']->gt($now->addSeconds(self::MAX_CLOCK_SKEW_SECONDS))) {
                $rejected++;

                continue;
            }

            $parsed[$point['recorded_at']->format('Y-m-d H:i:s.v')] = $point; // dedupe inside the batch
        }

        ksort($parsed);
        $accepted = $this->dropImpossibleJumps($driver, array_values($parsed), $rejected);

        if ($accepted === []) {
            return ['received' => $received, 'stored' => 0, 'rejected' => $rejected, 'duplicates' => 0, 'clock_adjusted' => $offset !== 0];
        }

        $rows = array_map(fn (array $p) => [
            'driver_id' => $driver->id,
            'location' => $p['point']->toMysqlBinary(),
            'accuracy' => $p['accuracy'],
            'speed' => $p['speed'],
            'bearing' => $p['bearing'],
            'recorded_at' => $p['recorded_at']->format('Y-m-d H:i:s.v'),
            'received_at' => $now->format('Y-m-d H:i:s.v'),
        ], $accepted);

        $stored = DB::table('driver_locations')->insertOrIgnore($rows);
        $duplicates = count($rows) - $stored;

        $newest = end($accepted);
        $this->updateCurrentLocation($driver, $newest);

        $ride = $driver->on_ride ? $driver->activeRide() : null;
        if ($ride !== null) {
            $this->storeBreadcrumb($ride, $driver, $accepted, $newest);
        }

        $this->broadcastToAdmin($driver->refresh(), $newest);

        return ['received' => $received, 'stored' => $stored, 'rejected' => $rejected, 'duplicates' => $duplicates, 'clock_adjusted' => $offset !== 0];
    }

    /** Seconds to add to device timestamps (0 when the clock is fine). */
    private function clockOffsetSeconds(string|int|float|null $sentAt, CarbonImmutable $now): int
    {
        if ($sentAt === null || $sentAt === '') {
            return 0;
        }

        $device = $this->parseTime($sentAt);
        if ($device === null) {
            return 0;
        }

        $skew = $now->getTimestamp() - $device->getTimestamp();

        return abs($skew) > self::MAX_CLOCK_SKEW_SECONDS ? $skew : 0;
    }

    /** @return array{point: Point, accuracy: ?float, speed: ?float, bearing: ?float, recorded_at: CarbonImmutable}|null */
    private function parse(array $raw, int $offset): ?array
    {
        if (! isset($raw['lat'], $raw['lng'], $raw['recorded_at']) || ! is_numeric($raw['lat']) || ! is_numeric($raw['lng'])) {
            return null;
        }

        $lat = (float) $raw['lat'];
        $lng = (float) $raw['lng'];
        if ($lat < -90 || $lat > 90 || $lng < -180 || $lng > 180 || ($lat == 0.0 && $lng == 0.0)) {
            return null;
        }

        $time = $this->parseTime($raw['recorded_at']);
        if ($time === null) {
            return null;
        }

        $num = fn ($v) => is_numeric($v) ? (float) $v : null;

        return [
            'point' => new Point($lat, $lng),
            'accuracy' => $num($raw['accuracy'] ?? null),
            'speed' => $num($raw['speed'] ?? null),
            'bearing' => $num($raw['bearing'] ?? null),
            'recorded_at' => $offset !== 0 ? $time->addSeconds($offset) : $time,
        ];
    }

    private function parseTime(string|int|float $value): ?CarbonImmutable
    {
        try {
            if (is_numeric($value)) {
                // epoch milliseconds (Android) or seconds
                $ms = (float) $value > 1e11 ? (float) $value : (float) $value * 1000;

                return CarbonImmutable::createFromTimestampMs($ms)->setTimezone(config('app.timezone'));
            }

            return CarbonImmutable::parse($value)->setTimezone(config('app.timezone'));
        } catch (\Throwable) {
            return null;
        }
    }

    /**
     * Drop GPS glitches: points that would need > 150 km/h from the previous good point.
     *
     * @param  list<array>  $points  sorted by time
     * @return list<array>
     */
    private function dropImpossibleJumps(Driver $driver, array $points, int &$rejected): array
    {
        $previous = DriverLocation::query()
            ->where('driver_id', $driver->id)
            ->where('recorded_at', '<', $points[0]['recorded_at'] ?? now())
            ->orderByDesc('recorded_at')
            ->first();

        $prev = $previous ? ['point' => $previous->location, 'recorded_at' => CarbonImmutable::instance($previous->recorded_at)] : null;
        $kept = [];

        foreach ($points as $p) {
            if ($prev !== null) {
                $seconds = max(1, abs($p['recorded_at']->getTimestampMs() - $prev['recorded_at']->getTimestampMs()) / 1000);
                $kmh = $prev['point']->distanceTo($p['point']) / $seconds * 3.6;

                if ($kmh > self::MAX_SPEED_KMH) {
                    $rejected++;

                    continue;
                }
            }

            $kept[] = $p;
            $prev = $p;
        }

        return $kept;
    }

    private function updateCurrentLocation(Driver $driver, array $newest): void
    {
        if ($driver->location_at !== null && $driver->location_at->gt($newest['recorded_at'])) {
            return; // an older batch arrived late (offline queue); keep the newer live position
        }

        $driver->forceFill([
            'location' => $newest['point'],
            'location_at' => $newest['recorded_at'],
            'location_accuracy' => $newest['accuracy'],
        ])->save();
    }

    /** @param list<array> $points */
    private function storeBreadcrumb(Ride $ride, Driver $driver, array $points, array $newest): void
    {
        $since = $ride->accepted_at ?? $ride->created_at;

        $rows = [];
        foreach ($points as $p) {
            if ($p['recorded_at']->lt($since)) {
                continue;
            }
            $rows[] = [
                'ride_id' => $ride->id,
                'driver_id' => $driver->id,
                'location' => $p['point']->toMysqlBinary(),
                'accuracy' => $p['accuracy'],
                'speed' => $p['speed'],
                'bearing' => $p['bearing'],
                'recorded_at' => $p['recorded_at']->format('Y-m-d H:i:s.v'),
            ];
        }

        if ($rows !== []) {
            RideLocation::query()->insert($rows);
        }

        Realtime::send(new DriverLocationUpdated('ride.'.$ride->id, [
            'ride_id' => $ride->id,
            'driver_id' => $driver->id,
            'lat' => $newest['point']->lat,
            'lng' => $newest['point']->lng,
            'accuracy' => $newest['accuracy'],
            'speed' => $newest['speed'],
            'bearing' => $newest['bearing'],
            'recorded_at' => $newest['recorded_at']->toIso8601String(),
        ]));
    }

    private function broadcastToAdmin(Driver $driver, array $newest): void
    {
        if (! Cache::add('admin-live:'.$driver->id, 1, self::ADMIN_THROTTLE_SECONDS)) {
            return;
        }

        Realtime::send(new DriverLocationUpdated('admin', DriverLiveState::payload($driver) + [
            'speed' => $newest['speed'],
            'bearing' => $newest['bearing'],
            'recorded_at' => $newest['recorded_at']->toIso8601String(),
        ]));
    }
}
