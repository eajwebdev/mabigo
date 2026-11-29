<?php

namespace App\Console\Commands;

use App\Support\Settings;
use Illuminate\Console\Command;
use Illuminate\Support\Facades\DB;

/**
 * Daily retention (Brief 3.3, RA 10173): idle tracking kept 30 days,
 * trip breadcrumbs 90 days (both editable in Settings).
 */
class PruneLocations extends Command
{
    protected $signature = 'mabigo:prune-locations';

    protected $description = 'Delete old tracking points (Data Privacy Act retention)';

    public function handle(): int
    {
        $driverCutoff = now()->subDays(Settings::int('driver_locations_retention_days'));
        $rideCutoff = now()->subDays(Settings::int('ride_locations_retention_days'));

        $d = $this->deleteInChunks('driver_locations', $driverCutoff);
        $r = $this->deleteInChunks('ride_locations', $rideCutoff);

        $this->info("Deleted {$d} driver location(s) before {$driverCutoff->toDateString()} and {$r} trip point(s) before {$rideCutoff->toDateString()}.");

        return self::SUCCESS;
    }

    private function deleteInChunks(string $table, $cutoff): int
    {
        $total = 0;
        do {
            $deleted = DB::table($table)->where('recorded_at', '<', $cutoff)->limit(5000)->delete();
            $total += $deleted;
        } while ($deleted > 0);

        return $total;
    }
}
