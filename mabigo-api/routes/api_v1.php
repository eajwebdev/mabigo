<?php

use App\Http\Controllers\Api\V1\DeepHealthController;
use App\Http\Controllers\Api\V1\DriverAccountController;
use App\Http\Controllers\Api\V1\DriverAuthController;
use App\Http\Controllers\Api\V1\DriverAvailabilityController;
use App\Http\Controllers\Api\V1\DriverRideController;
use App\Http\Controllers\Api\V1\GuestController;
use App\Http\Controllers\Api\V1\HealthController;
use App\Http\Controllers\Api\V1\LookupController;
use App\Http\Controllers\Api\V1\RideController;
use Illuminate\Broadcasting\BroadcastController;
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
Route::get('/health/deep', DeepHealthController::class)->middleware('throttle:30,1')->name('api.v1.health.deep');
Route::get('/config', [LookupController::class, 'config']);

// Private channel auth for the apps (Bearer token). Channels: routes/channels.php
Route::match(['get', 'post'], '/broadcasting/auth', [BroadcastController::class, 'authenticate'])
    ->middleware('auth:sanctum');

// ---------------------------------------------------------------- Passengers
Route::prefix('guest')->group(function () {
    Route::post('/session', [GuestController::class, 'session'])->middleware('throttle:guest-session');
    Route::post('/google', [GuestController::class, 'google'])->middleware('throttle:google');
    Route::post('/otp/request', [GuestController::class, 'requestOtp'])->middleware('throttle:otp');

    Route::middleware(['auth:sanctum', 'guest.active'])->group(function () {
        Route::get('/me', [GuestController::class, 'me']);
        Route::put('/profile', [GuestController::class, 'updateProfile']);
        Route::put('/fcm-token', [GuestController::class, 'fcmToken']);
    });
});

// Lists + estimates (guest or driver token)
Route::middleware('auth:sanctum')->group(function () {
    Route::get('/barangays', [LookupController::class, 'barangays']);
    Route::get('/places', [LookupController::class, 'places']);
    Route::get('/fare/estimate', [LookupController::class, 'fareEstimate']);
    Route::get('/drivers/nearby', [LookupController::class, 'nearbyDrivers']);
});

// Booking (guest)
Route::middleware(['auth:sanctum', 'guest.active'])->group(function () {
    Route::post('/rides', [RideController::class, 'store']);
    Route::get('/rides', [RideController::class, 'index']);
    Route::get('/rides/active', [RideController::class, 'active']);
    Route::post('/rides/{ride}/rate', [RideController::class, 'rate'])->whereNumber('ride');
});

// Either party of a ride (guest owner or assigned driver)
Route::middleware('auth:sanctum')->group(function () {
    Route::get('/rides/{ride}', [RideController::class, 'show'])->whereNumber('ride');
    Route::post('/rides/{ride}/cancel', [RideController::class, 'cancel'])->whereNumber('ride');
    Route::post('/rides/{ride}/sos', [RideController::class, 'sos'])->whereNumber('ride');
    Route::post('/rides/{ride}/report', [RideController::class, 'report'])->whereNumber('ride');
});

// ------------------------------------------------------------------- Drivers
Route::prefix('driver')->group(function () {
    Route::post('/otp/request', [DriverAuthController::class, 'requestOtp'])->middleware('throttle:otp');
    Route::post('/otp/verify', [DriverAuthController::class, 'verifyOtp'])->middleware('throttle:otp-verify');
    Route::post('/google', [DriverAuthController::class, 'google'])->middleware('throttle:google');

    Route::middleware(['auth:sanctum', 'driver'])->group(function () {
        Route::get('/me', [DriverAccountController::class, 'me']);
        Route::post('/profile', [DriverAccountController::class, 'updateProfile']);
        Route::post('/documents', [DriverAccountController::class, 'uploadDocument']);
        Route::post('/submit', [DriverAccountController::class, 'submit']);
        Route::put('/fcm-token', [DriverAccountController::class, 'fcmToken']);
        Route::post('/offline', [DriverAvailabilityController::class, 'offline']);
        Route::post('/logout', [DriverAuthController::class, 'logout']);
        Route::get('/rides', [DriverRideController::class, 'history']);
        Route::get('/rides/active', [DriverRideController::class, 'active']);
        Route::get('/stats', [DriverRideController::class, 'stats']);

        // Only admin-approved drivers with a valid license (403 NOT_APPROVED / SUSPENDED / LICENSE_EXPIRED).
        Route::middleware('driver.approved')->group(function () {
            Route::post('/online', [DriverAvailabilityController::class, 'online']);
            Route::post('/location', [DriverRideController::class, 'location'])->middleware('throttle:driver-location');
            Route::get('/offers/current', [DriverRideController::class, 'currentOffer']);
        });
    });
});

// Trip steps (approved driver)
Route::middleware(['auth:sanctum', 'driver', 'driver.approved'])->group(function () {
    Route::post('/rides/{ride}/accept', [DriverRideController::class, 'accept'])->whereNumber('ride');
    Route::post('/rides/{ride}/decline', [DriverRideController::class, 'decline'])->whereNumber('ride');
    Route::post('/rides/{ride}/arrived', [DriverRideController::class, 'arrived'])->whereNumber('ride');
    Route::post('/rides/{ride}/start', [DriverRideController::class, 'start'])->whereNumber('ride');
    Route::post('/rides/{ride}/complete', [DriverRideController::class, 'complete'])->whereNumber('ride');
    Route::post('/rides/{ride}/no-show', [DriverRideController::class, 'noShow'])->whereNumber('ride');
});
