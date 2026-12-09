<?php

use App\Http\Controllers\Admin\DocumentController;
use App\Http\Controllers\Admin\MapDataController;
use App\Http\Controllers\LandingController;
use App\Http\Controllers\TripShareController;
use App\Livewire\Admin;
use Illuminate\Http\Request;
use Illuminate\Support\Facades\Auth;
use Illuminate\Support\Facades\Route;

// Public landing page + APK downloads.
Route::get('/', [LandingController::class, 'show'])->name('home');
Route::get('/download/{app}', [LandingController::class, 'download'])
    ->whereIn('app', ['passenger', 'driver'])->middleware('throttle:30,1')->name('download');

// Privacy policy + terms (linked from both apps and the Play listing).
Route::view('/privacy', 'legal.privacy')->name('legal.privacy');
Route::view('/terms', 'legal.terms')->name('legal.terms');

// Share-trip page for the passenger's family (token = secret link).
Route::get('/t/{token}', [TripShareController::class, 'show'])->name('trip.share');
Route::get('/t/{token}/status', [TripShareController::class, 'status'])->middleware('throttle:60,1')->name('trip.share.status');

Route::prefix('admin')->name('admin.')->group(function () {
    Route::get('/login', Admin\Auth\Login::class)->middleware('guest')->name('login');

    Route::post('/logout', function (Request $request) {
        Auth::guard('web')->logout();
        $request->session()->invalidate();
        $request->session()->regenerateToken();

        return redirect()->route('admin.login');
    })->name('logout');

    Route::middleware('admin')->group(function () {
        Route::get('/', Admin\Dashboard::class)->name('dashboard');
        Route::get('/approvals', Admin\Approvals\Queue::class)->name('approvals');
        Route::get('/approvals/{driver}', Admin\Approvals\Review::class)->name('approvals.review');
        Route::get('/drivers', Admin\Drivers\Index::class)->name('drivers');
        Route::get('/drivers/{driver}', Admin\Drivers\Show::class)->name('drivers.show');
        Route::get('/live-map', Admin\LiveMap::class)->name('live-map');
        Route::get('/history', Admin\DriverHistory::class)->name('history');
        Route::get('/rides', Admin\Rides\Index::class)->name('rides');
        Route::get('/rides/{ride}', Admin\Rides\Show::class)->name('rides.show');
        Route::get('/sos', Admin\SosAlerts::class)->name('sos');
        Route::get('/reports', Admin\ReportsAndBlocks::class)->name('reports');
        Route::get('/fares', Admin\FareMatrixPage::class)->name('fares');
        Route::get('/settings', Admin\SettingsPage::class)->name('settings');
        Route::get('/app-updates', Admin\AppUpdates::class)->name('app-updates');
        Route::get('/admins', Admin\Admins::class)->middleware('admin:super')->name('admins');
        Route::view('/about', 'admin.about')->name('about');

        // JSON for the map pages (session-authenticated)
        Route::get('/data/live/drivers', [MapDataController::class, 'liveDrivers'])->name('data.live');
        Route::get('/data/live/drivers/{driver}', [MapDataController::class, 'liveDriver'])->name('data.live.driver');
        Route::get('/data/sos/open', [MapDataController::class, 'openSos'])->name('data.sos');
        Route::get('/history/export', [MapDataController::class, 'exportHistory'])->name('history.export');

        // Private driver documents: admin session + short-lived signed URL.
        Route::get('/documents/{path}', DocumentController::class)
            ->where('path', '.*')
            ->middleware('signed')
            ->name('documents.show');
    });
});

// Laravel's auth middleware redirects guests to the route named "login".
Route::redirect('/login', '/admin/login')->name('login');
