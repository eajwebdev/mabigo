<?php

use App\Http\Controllers\Admin\DocumentController;
use App\Livewire\Admin\Dashboard;
use Illuminate\Support\Facades\Route;

Route::redirect('/', '/admin');

Route::prefix('admin')->name('admin.')->group(function () {
    Route::get('/', Dashboard::class)->name('dashboard');

    // Placeholder sign-in page; the real Livewire login is built in Prompt 04.
    Route::view('/login', 'admin.login')->name('login');

    // Private driver documents: signed URL + signed-in user required.
    Route::get('/documents/{path}', DocumentController::class)
        ->where('path', '.*')
        ->middleware(['auth', 'signed'])
        ->name('documents.show');
});

// Laravel's auth middleware redirects guests to the route named "login".
Route::redirect('/login', '/admin/login')->name('login');
