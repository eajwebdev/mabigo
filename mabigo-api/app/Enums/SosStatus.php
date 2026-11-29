<?php

namespace App\Enums;

use App\Enums\Concerns\HasValues;

enum SosStatus: string
{
    use HasValues;

    case Open = 'open';
    case Handled = 'handled';
}
