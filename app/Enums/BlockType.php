<?php

namespace App\Enums;

use App\Enums\Concerns\HasValues;

enum BlockType: string
{
    use HasValues;

    case Phone = 'phone';
    case Device = 'device';
}
