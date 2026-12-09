<?php

namespace App\Services\Sms;

use Illuminate\Support\Facades\Http;
use RuntimeException;

/**
 * Semaphore (semaphore.co), a Philippine SMS gateway.
 * .env: SMS_DRIVER=semaphore, SMS_API_KEY=..., SMS_SENDER_NAME=MABIGO (registered sender name).
 */
class SemaphoreSmsSender implements SmsSender
{
    public function __construct(
        private readonly string $apiKey,
        private readonly string $senderName,
        private readonly string $endpoint = 'https://api.semaphore.co/api/v4/messages',
    ) {}

    public function send(string $phone, string $message): void
    {
        if ($this->apiKey === '') {
            throw new RuntimeException('SMS_API_KEY is not set.');
        }

        $response = Http::asForm()
            ->timeout(15)
            ->retry(2, 500, throw: false)
            // No sender name = Semaphore's default sender, usable before "MABIGO" is registered.
            ->post($this->endpoint, array_filter([
                'apikey' => $this->apiKey,
                'number' => ltrim($phone, '+'),
                'message' => $message,
                'sendername' => $this->senderName,
            ], fn ($v) => $v !== ''));

        if ($response->failed()) {
            throw new RuntimeException('Semaphore SMS failed with HTTP '.$response->status());
        }
    }
}
