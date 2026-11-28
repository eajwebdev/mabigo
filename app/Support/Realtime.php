<?php

namespace App\Support;

use Illuminate\Support\Facades\Cache;
use Illuminate\Support\Facades\Log;
use Throwable;

/**
 * Best-effort broadcast: if Reverb is down the request must still succeed
 * (data is saved; apps fall back to polling, Prompt 09).
 *
 * Circuit breaker: after a failed broadcast, broadcasting is skipped for
 * 30 s so every location upload does not wait on a dead WebSocket server.
 */
final class Realtime
{
    public const COOL_DOWN_SECONDS = 30;

    private const DOWN_KEY = 'realtime:down';

    public static function send(object $event): void
    {
        if (Cache::get(self::DOWN_KEY)) {
            return;
        }

        try {
            event($event);
        } catch (Throwable $e) {
            Cache::put(self::DOWN_KEY, true, self::COOL_DOWN_SECONDS);
            Log::warning('Realtime broadcast failed; pausing broadcasts for '.self::COOL_DOWN_SECONDS.' s: '.$e->getMessage(), ['event' => $event::class]);
        }
    }

    public static function isPaused(): bool
    {
        return (bool) Cache::get(self::DOWN_KEY);
    }
}
