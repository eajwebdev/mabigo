<?php

namespace Database\Seeders;

use App\Enums\VehicleType;
use App\Models\FareMatrix;
use Illuminate\Database\Seeder;

/**
 * TODO: LGU-approved values. These fares are PLACEHOLDERS until the LGU
 * provides the approved fare matrix and ordinance number (Prompt 11).
 */
class FareMatrixSeeder extends Seeder
{
    public function run(): void
    {
        $rows = [
            VehicleType::HabalHabal->value => ['base_fare' => 20, 'per_km' => 10, 'minimum_fare' => 20],
            VehicleType::Pedicab->value => ['base_fare' => 10, 'per_km' => 5, 'minimum_fare' => 10],
        ];

        foreach ($rows as $type => $fare) {
            FareMatrix::query()->firstOrCreate(
                ['vehicle_type' => $type, 'ordinance_no' => 'TODO'],
                $fare + ['effective_from' => '2026-01-01'],
            );
        }
    }
}
