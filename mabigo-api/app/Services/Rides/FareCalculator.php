<?php

namespace App\Services\Rides;

use App\Enums\VehicleType;
use App\Models\FareMatrix;
use App\Support\Geo\Point;
use App\Support\Settings;

/** Fare from the LGU fare matrix; road distance ≈ straight line × 1.4 (Prompt 05). */
class FareCalculator
{
    public function roadKm(Point $from, Point $to): float
    {
        return round($from->distanceTo($to) / 1000 * Settings::float('road_factor'), 2);
    }

    /** @return array{distance_km: float, fare: ?float, fare_low: ?float, fare_high: ?float, currency: string, ordinance_no: ?string} */
    public function estimate(VehicleType $type, Point $from, Point $to): array
    {
        $km = $this->roadKm($from, $to);
        $matrix = FareMatrix::current($type);

        if ($matrix === null) {
            return ['distance_km' => $km, 'fare' => null, 'fare_low' => null, 'fare_high' => null, 'currency' => 'PHP', 'ordinance_no' => null];
        }

        $straightKm = $from->distanceTo($to) / 1000;

        return [
            'distance_km' => $km,
            'fare' => $matrix->fareFor($km),
            // Range: from a fairly direct route (×1.2) to a winding one (×1.6).
            'fare_low' => $matrix->fareFor(round($straightKm * 1.2, 2)),
            'fare_high' => $matrix->fareFor(round($straightKm * 1.6, 2)),
            'currency' => 'PHP',
            'ordinance_no' => $matrix->ordinance_no,
        ];
    }
}
