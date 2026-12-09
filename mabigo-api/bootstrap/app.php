<?php

use App\Exceptions\ApiExceptionRenderer;
use App\Http\Middleware\EnsureAdmin;
use App\Http\Middleware\EnsureApprovedDriver;
use App\Http\Middleware\EnsureAppVersion;
use App\Http\Middleware\EnsureDriver;
use App\Http\Middleware\EnsureGuestActive;
use App\Http\Middleware\SetContentLength;
use Illuminate\Foundation\Application;
use Illuminate\Foundation\Configuration\Exceptions;
use Illuminate\Foundation\Configuration\Middleware;
use Illuminate\Http\Request;

return Application::configure(basePath: dirname(__DIR__))
    ->withRouting(
        web: __DIR__.'/../routes/web.php',
        api: __DIR__.'/../routes/api_v1.php',
        apiPrefix: 'api/v1',
        commands: __DIR__.'/../routes/console.php',
        channels: __DIR__.'/../routes/channels.php',
        health: '/up',
    )
    ->withMiddleware(function (Middleware $middleware) {
        $middleware->alias([
            'guest.active' => EnsureGuestActive::class,
            'driver' => EnsureDriver::class,
            'driver.approved' => EnsureApprovedDriver::class,
            'admin' => EnsureAdmin::class,
        ]);
        $middleware->api(prepend: [SetContentLength::class, EnsureAppVersion::class]);
        $middleware->redirectUsersTo(fn () => route('admin.dashboard'));
    })
    ->withExceptions(function (Exceptions $exceptions) {
        // Every API error uses { message, errors, code }.
        $exceptions->render(function (Throwable $e, Request $request) {
            if ($request->is('api/*')) {
                return app(ApiExceptionRenderer::class)->render($e);
            }
        });
    })->create();
