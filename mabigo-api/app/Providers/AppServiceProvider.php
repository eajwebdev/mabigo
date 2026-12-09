<?php

namespace App\Providers;

use App\Services\Push\FcmPushSender;
use App\Services\Push\LogPushSender;
use App\Services\Push\PushSender;
use App\Services\Sms\SmsGateway;
use App\Services\Sms\SmsSender;
use Illuminate\Cache\RateLimiting\Limit;
use Illuminate\Http\Request;
use Illuminate\Support\Facades\RateLimiter;
use Illuminate\Support\ServiceProvider;
use Kreait\Firebase\Contract\Messaging;

class AppServiceProvider extends ServiceProvider
{
    public function register(): void
    {
        // Resolved on every use, so a provider or key changed in Admin > Settings applies at once
        // (also inside the long-running queue worker).
        $this->app->bind(SmsSender::class, fn () => SmsGateway::sender());

        $this->app->singleton(PushSender::class, function ($app) {
            $credentials = (string) config('firebase.projects.app.credentials', '');
            $path = $credentials !== '' && ! str_starts_with($credentials, '/') && ! preg_match('/^[A-Za-z]:\\\\/', $credentials)
                ? base_path($credentials)
                : $credentials;

            if ($credentials !== '' && is_file($path)) {
                return new FcmPushSender($app->make(Messaging::class));
            }

            return new LogPushSender;
        });
    }

    public function boot(): void
    {
        RateLimiter::for('guest-session', fn (Request $request) => Limit::perMinute(20)->by($request->ip()));
        RateLimiter::for('google', fn (Request $request) => Limit::perMinute(20)->by($request->ip()));
        RateLimiter::for('otp', fn (Request $request) => Limit::perMinute(10)->by($request->ip()));
        // Trip mode sends a batch every ~5 s; allow bursts after reconnecting.
        RateLimiter::for('driver-location', fn (Request $request) => Limit::perMinute(60)->by('driver:'.$request->user()?->id));
        RateLimiter::for('otp-verify', fn (Request $request) => [
            Limit::perMinute(10)->by('ip:'.$request->ip()),
            Limit::perMinute(6)->by('phone:'.preg_replace('/\D/', '', (string) $request->input('phone'))),
        ]);
    }
}
