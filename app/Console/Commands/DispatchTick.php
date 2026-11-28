<?php

namespace App\Console\Commands;

use App\Services\Rides\RideDispatcher;
use Illuminate\Console\Command;

/**
 * Matching heartbeat (Prompt 05), scheduled every 5 seconds:
 * expires unanswered offers (20 s), widens the search after 30 s, and
 * expires rides nobody accepted within 3 minutes.
 */
class DispatchTick extends Command
{
    protected $signature = 'mabigo:dispatch-tick {--loop : Keep running every 5 s (for local dev without the scheduler)}';

    protected $description = 'Expire offers, escalate and expire searching rides';

    public function handle(RideDispatcher $dispatcher): int
    {
        do {
            $stats = $dispatcher->tick();

            if ($this->option('loop') || array_sum($stats) > 0) {
                $this->line(sprintf('[%s] expired offers %d, escalated %d, expired rides %d', now()->format('H:i:s'), $stats['expired_offers'], $stats['escalated'], $stats['expired_rides']));
            }

            if ($this->option('loop')) {
                sleep(5);
            }
        } while ($this->option('loop'));

        return self::SUCCESS;
    }
}
