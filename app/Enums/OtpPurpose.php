<?php

namespace App\Enums;

use App\Enums\Concerns\HasValues;

enum OtpPurpose: string
{
    use HasValues;

    case DriverLogin = 'driver_login';
    case GuestVerify = 'guest_verify';
}
