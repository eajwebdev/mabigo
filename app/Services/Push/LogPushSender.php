<?php

namespace App\Services\Push;

use Illuminate\Support\Facades\Log;

/** Used when no Firebase service account is configured (local dev, tests). */
class LogPushSender implements PushSender
{
    public function send(string $token, array $data, ?string $title = null, ?string $body = null): void
    {
        Log::info('[PUSH] '.substr($token, 0, 12).'… '.($title ? "{$title}: {$body} " : '').json_encode($data));
    }
}
