<?php

namespace App\Services\Sms;

use Illuminate\Support\Facades\Log;

/** Local development: writes SMS to the Laravel log instead of sending. */
class LogSmsSender implements SmsSender
{
    public function send(string $phone, string $message): void
    {
        Log::info('[SMS] to '.$phone.': '.$message);
    }
}
