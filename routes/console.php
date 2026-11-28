<?php

use Illuminate\Support\Facades\Schedule;

/*
| Scheduler: run `php artisan schedule:work` locally, or a cron entry
| `* * * * * php /path/to/artisan schedule:run` on the server.
*/

// Brief 3.2: license expiry warnings (30 / 7 days) and auto-suspend on the expiry date.
Schedule::command('mabigo:license-check')->dailyAt('00:10')->withoutOverlapping();
