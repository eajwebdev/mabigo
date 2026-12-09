<?php

namespace App\Services\Sms;

use Illuminate\Support\Facades\Http;
use RuntimeException;

/**
 * UniSMS (unismsapi.com), a Philippine SMS gateway.
 * POST https://unismsapi.com/api/sms, HTTP Basic auth with the secret key as the user name.
 * New accounts get a default sender ID that reaches Globe and DITO only (not Smart/TNT/Sun).
 */
class UniSmsSender implements SmsSender
{
    public function __construct(
        private readonly string $secretKey,
        private readonly string $senderId,
        private readonly string $endpoint = 'https://unismsapi.com/api/sms',
    ) {}

    public function send(string $phone, string $message): void
    {
        if ($this->secretKey === '') {
            throw new RuntimeException('The UniSMS secret key is not set.');
        }

        $response = Http::withBasicAuth($this->secretKey, '')
            ->acceptJson()
            ->asJson()
            ->timeout(15)
            ->retry(2, 500, throw: false)
            ->post($this->endpoint, array_filter([
                'recipient' => '+'.ltrim($phone, '+'),
                'content' => mb_substr($message, 0, 670),
                'sender_id' => $this->senderId,
            ], fn ($v) => $v !== ''));

        if ($response->failed()) {
            throw new RuntimeException('UniSMS failed with HTTP '.$response->status());
        }
    }
}
