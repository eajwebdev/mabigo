<?php

namespace App\Enums;

use App\Enums\Concerns\HasValues;

enum DocumentStatus: string
{
    use HasValues;

    case Pending = 'pending';
    case Accepted = 'accepted';
    case Rejected = 'rejected';
}
