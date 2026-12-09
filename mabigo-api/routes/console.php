<?php

use App\Jobs\QueueHeartbeat;
use App\Support\Heartbeat;
use Illuminate\Support\Facades\Schedule;

/*
| Scheduler: run `php artisan schedule:work` locally, or a cron entry
| `* * * * * php /path/to/artisan schedule:run` on the server.
*/

// Proof of life for GET /api/v1/health/deep and `mabigo:preflight`.
Schedule::call(function () {
    Heartbeat::beat('scheduler');
    QueueHeartbeat::dispatch();
})->name('mabigo-heartbeat')->everyMinute();

// Prompt 05: offers time out (20 s), search widens (30 s), rides expire (3 min).
Schedule::command('mabigo:dispatch-tick')->everyFiveSeconds()->withoutOverlapping(1);

// Prompt 05: drivers silent for 3 minutes go offline.
Schedule::command('mabigo:stale-drivers')->everyMinute()->withoutOverlapping();

// Shared hosting without Supervisor: one worker per minute, started by the scheduler. Jobs wait
// at most a few seconds (--sleep=2). Never on a VPS: Supervisor already runs the workers there.
if (config('mabigo.queue_via_scheduler')) {
    Schedule::command('queue:work --max-time=55 --sleep=2 --tries=3')
        ->name('mabigo-queue-worker')->everyMinute()->withoutOverlapping(2)->runInBackground();
}

// Brief 3.3: retention 30 days (idle tracking) / 90 days (trip breadcrumbs).
Schedule::command('mabigo:prune-locations')->dailyAt('02:30')->withoutOverlapping();

// Brief 3.2: license expiry warnings (30 / 7 days) and auto-suspend on the expiry date.
Schedule::command('mabigo:license-check')->dailyAt('00:10')->withoutOverlapping();
