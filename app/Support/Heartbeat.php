<?php

namespace App\Support;

use Illuminate\Support\Facades\Cache;
use Illuminate\Support\Facades\DB;
use Throwable;

/**
 * Proof that the background processes are alive. Bookings need both: the
 * scheduler widens and expires searches, the queue sends SMS and pushes.
 */
class Heartbeat
{
    public const STALE_SECONDS = 180;

    public static function beat(string $name): void
    {
        Cache::put("mabigo.heartbeat.{$name}", now()->timestamp, now()->addDay());
    }

    public static function isAlive(string $name): bool
    {
        $last = Cache::get("mabigo.heartbeat.{$name}");

        return is_numeric($last) && now()->timestamp - (int) $last <= self::STALE_SECONDS;
    }

    /** @return array{database: bool, scheduler: bool, queue: bool} */
    public static function checks(): array
    {
        $safe = function (callable $check): bool {
            try {
                return (bool) $check();
            } catch (Throwable) {
                return false;
            }
        };

        return [
            'database' => $safe(fn () => DB::select('select 1') !== []),
            'scheduler' => $safe(fn () => self::isAlive('scheduler')),
            'queue' => $safe(fn () => self::isAlive('queue')),
        ];
    }
}
