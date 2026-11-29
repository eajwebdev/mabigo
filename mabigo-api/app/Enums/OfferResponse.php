<?php

namespace App\Enums;

use App\Enums\Concerns\HasValues;

enum OfferResponse: string
{
    use HasValues;

    case Pending = 'pending';
    case Accepted = 'accepted';
    case Declined = 'declined';
    case Expired = 'expired';
    case Taken = 'taken';
}
