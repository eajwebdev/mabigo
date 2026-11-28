<?php

use App\Http\Controllers\Api\V1\HealthController;
use Illuminate\Support\Facades\Route;

/*
|--------------------------------------------------------------------------
| MabiGo API v1
|--------------------------------------------------------------------------
|
| Every route here is served under /api/v1 (see bootstrap/app.php) with the
| `api` middleware group. Errors are always JSON:
| { "message": "...", "errors": { field: [..] }, "code": "SNAKE_CASE_CODE" }
|
*/

Route::get('/health', HealthController::class)->name('api.v1.health');
