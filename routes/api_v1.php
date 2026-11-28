<?php

use App\Http\Controllers\Api\V1\DriverAccountController;
use App\Http\Controllers\Api\V1\DriverAuthController;
use App\Http\Controllers\Api\V1\DriverAvailabilityController;
use App\Http\Controllers\Api\V1\GuestController;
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

// ---------------------------------------------------------------- Passengers
Route::prefix('guest')->group(function () {
    Route::post('/session', [GuestController::class, 'session'])->middleware('throttle:guest-session');
    Route::post('/otp/request', [GuestController::class, 'requestOtp'])->middleware('throttle:otp');

    Route::middleware(['auth:sanctum', 'guest.active'])->group(function () {
        Route::get('/me', [GuestController::class, 'me']);
        Route::put('/profile', [GuestController::class, 'updateProfile']);
        Route::put('/fcm-token', [GuestController::class, 'fcmToken']);
    });
});

// ------------------------------------------------------------------- Drivers
Route::prefix('driver')->group(function () {
    Route::post('/otp/request', [DriverAuthController::class, 'requestOtp'])->middleware('throttle:otp');
    Route::post('/otp/verify', [DriverAuthController::class, 'verifyOtp'])->middleware('throttle:otp-verify');

    Route::middleware(['auth:sanctum', 'driver'])->group(function () {
        Route::get('/me', [DriverAccountController::class, 'me']);
        Route::post('/profile', [DriverAccountController::class, 'updateProfile']);
        Route::post('/documents', [DriverAccountController::class, 'uploadDocument']);
        Route::post('/submit', [DriverAccountController::class, 'submit']);
        Route::put('/fcm-token', [DriverAccountController::class, 'fcmToken']);
        Route::post('/offline', [DriverAvailabilityController::class, 'offline']);
        Route::post('/logout', [DriverAuthController::class, 'logout']);

        // Only admin-approved drivers with a valid license (403 NOT_APPROVED / SUSPENDED / LICENSE_EXPIRED).
        Route::middleware('driver.approved')->group(function () {
            Route::post('/online', [DriverAvailabilityController::class, 'online']);
        });
    });
});
