<?php

namespace App\Services;

use App\Models\Driver;
use App\Models\DriverLocation;
use App\Models\Ride;
use Carbon\CarbonImmutable;

/**
 * One driver's movement for one day: driver_locations merged with trip
 * breadcrumbs, trips marked, and gaps > 2 minutes flagged (Prompt 09 audit).
 */
class DriverHistoryService
{
    public const GAP_SECONDS = 120;

    /** @return array{points: list<array>, trips: list<array>, gaps: list<array>, vehicle_type: ?string, summary: array} */
    public function forDay(Driver $driver, string $date): array
    {
        $start = CarbonImmutable::parse($date, config('app.timezone'))->startOfDay();
        $end = $start->endOfDay();

        $rides = Ride::query()
            ->where('driver_id', $driver->id)
            ->where(fn ($q) => $q->whereBetween('accepted_at', [$start, $end])->orWhereBetween('completed_at', [$start, $end]))
            ->orderBy('accepted_at')
            ->get();

        $windows = $rides->map(fn (Ride $r) => [
            'id' => $r->id,
            'from' => $r->accepted_at ?? $r->created_at,
            'to' => $r->completed_at ?? $r->cancelled_at ?? $r->updated_at,
        ]);

        $rows = DriverLocation::query()
            ->where('driver_id', $driver->id)
            ->whereBetween('recorded_at', [$start, $end])
            ->orderBy('recorded_at')
            ->get();

        $points = [];
        $gaps = [];
        $prev = null;

        foreach ($rows as $row) {
            $t = CarbonImmutable::instance($row->recorded_at);
            $rideId = $windows->first(fn ($w) => $t->betweenIncluded($w['from'], $w['to']))['id'] ?? null;
            $gap = $prev !== null && $t->getTimestamp() - $prev->getTimestamp() > self::GAP_SECONDS;

            if ($gap) {
                $gaps[] = [
                    'from' => $prev->toIso8601String(),
                    'to' => $t->toIso8601String(),
                    'minutes' => round(($t->getTimestamp() - $prev->getTimestamp()) / 60, 1),
                ];
            }

            $points[] = [
                'lat' => $row->location->lat,
                'lng' => $row->location->lng,
                't' => $t->toIso8601String(),
                'speed' => $row->speed,
                'accuracy' => $row->accuracy,
                'ride_id' => $rideId,
                'gap_before' => $gap,
            ];
            $prev = $t;
        }

        $trips = $rides->map(fn (Ride $r) => [
            'id' => $r->id,
            'code' => $r->code,
            'status' => $r->status->value,
            'accepted_at' => $r->accepted_at?->toIso8601String(),
            'completed_at' => $r->completed_at?->toIso8601String(),
            'pickup' => $r->pickup?->toArray(),
            'dropoff' => $r->dropoff?->toArray(),
        ])->values()->all();

        return [
            'points' => $points,
            'trips' => $trips,
            'gaps' => $gaps,
            'vehicle_type' => $driver->vehicle_type?->value,
            'summary' => [
                'points' => count($points),
                'first' => $points[0]['t'] ?? null,
                'last' => $points[count($points) - 1]['t'] ?? null,
                'trips' => count($trips),
                'gaps' => count($gaps),
                'km' => round($this->distanceKm($rows), 1),
            ],
        ];
    }

    private function distanceKm($rows): float
    {
        $m = 0.0;
        for ($i = 1; $i < count($rows); $i++) {
            $m += $rows[$i - 1]->location->distanceTo($rows[$i]->location);
        }

        return $m / 1000;
    }
}
