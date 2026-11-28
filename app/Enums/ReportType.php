<?php

namespace App\Enums;

use App\Enums\Concerns\HasValues;

enum ReportType: string
{
    use HasValues;

    case NoShow = 'no_show';
    case Rude = 'rude';
    case Unsafe = 'unsafe';
    case Overcharge = 'overcharge';
    case Other = 'other';
}
