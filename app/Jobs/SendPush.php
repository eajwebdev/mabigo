<?php

namespace App\Jobs;

use App\Services\Push\PushSender;
use Illuminate\Contracts\Queue\ShouldQueue;
use Illuminate\Foundation\Queue\Queueable;

class SendPush implements ShouldQueue
{
    use Queueable;

    public int $tries = 3;

    /**
     * @param  array<string, string>  $data
     */
    public function __construct(
        public readonly string $token,
        public readonly array $data,
        public readonly ?string $title = null,
        public readonly ?string $body = null,
    ) {}

    public function handle(PushSender $push): void
    {
        $push->send($this->token, $this->data, $this->title, $this->body);
    }
}
