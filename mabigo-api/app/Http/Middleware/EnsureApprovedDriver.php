<?php

namespace App\Http\Middleware;

use App\Enums\DriverStatus;
use App\Exceptions\ApiException;
use App\Models\User;
use Closure;
use Illuminate\Http\Request;
use Symfony\Component\HttpFoundation\Response;

/**
 * `driver.approved` (Brief 3.2): only admin-approved drivers with a valid
 * license may go online, send locations or accept rides.
 * Must run after `driver`.
 */
class EnsureApprovedDriver
{
    public function handle(Request $request, Closure $next): Response
    {
        /** @var User $user */
        $user = $request->user();
        $driver = $user->driver;

        if ($driver->status === DriverStatus::Suspended) {
            $this->forceOffline($driver);

            throw new ApiException(
                'Your account is suspended'.($driver->status_reason ? ': '.$driver->status_reason : '.'),
                'SUSPENDED',
                403,
            );
        }

        if ($driver->status !== DriverStatus::Approved) {
            $this->forceOffline($driver);

            throw new ApiException('Your account is not approved yet.', 'NOT_APPROVED', 403);
        }

        if ($driver->licenseExpired()) {
            $this->forceOffline($driver);

            throw new ApiException('Your driver\'s license has expired. Please upload your new license.', 'LICENSE_EXPIRED', 403);
        }

        return $next($request);
    }

    private function forceOffline($driver): void
    {
        if ($driver->is_online) {
            $driver->forceFill(['is_online' => false])->save();
        }
    }
}
