<?php

namespace App\Enums;

use App\Enums\Concerns\HasValues;

enum VehicleType: string
{
    use HasValues;

    case HabalHabal = 'habal_habal';
    case Pedicab = 'pedicab';

    public function label(): string
    {
        return match ($this) {
            self::HabalHabal => 'Habal-habal',
            self::Pedicab => 'Pedicab',
        };
    }

    /** Minimum speed used for ETA (Prompt 09), km/h. */
    public function minEtaSpeedKmh(): float
    {
        return match ($this) {
            self::HabalHabal => 15.0,
            self::Pedicab => 8.0,
        };
    }
}
