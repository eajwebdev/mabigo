<?php

namespace App\Support;

use Illuminate\Support\Facades\Log;
use Throwable;

/**
 * Best-effort broadcast: if Reverb is down the request must still succeed
 * (data is saved; apps fall back to polling, Prompt 09).
 */
final class Realtime
{
    public static function send(object $event): void
    {
        try {
            event($event);
        } catch (Throwable $e) {
            Log::warning('Realtime broadcast failed: '.$e->getMessage(), ['event' => $event::class]);
        }
    }
}
