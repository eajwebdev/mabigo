<?php

namespace App\Enums;

use App\Enums\Concerns\HasValues;

enum Party: string
{
    use HasValues;

    case Guest = 'guest';
    case Driver = 'driver';
}
