<?php

namespace App\Http\Middleware;

use App\Enums\DriverStatus;
use App\Exceptions\ApiException;
use App\Models\User;
use Closure;
use Illuminate\Http\Request;
use Symfony\Component\HttpFoundation\Response;

/** `driver`: the token must belong to an active driver login. */
class EnsureDriver
{
    public function handle(Request $request, Closure $next): Response
    {
        $user = $request->user();

        if (! $user instanceof User || ! $user->isDriver() || ! $user->tokenCan('driver')) {
            throw new ApiException('This endpoint is for drivers.', 'FORBIDDEN', 403);
        }

        if (! $user->is_active) {
            throw new ApiException('This driver account is disabled. Please contact the LGU.', 'ACCOUNT_DISABLED', 403);
        }

        $user->driver ?? $user->driver()->create(['status' => DriverStatus::Draft]);

        return $next($request);
    }
}
