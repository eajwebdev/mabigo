<?php

namespace App\Enums;

use App\Enums\Concerns\HasValues;

enum CancelledBy: string
{
    use HasValues;

    case Guest = 'guest';
    case Driver = 'driver';
    case Admin = 'admin';
    case System = 'system';
}
