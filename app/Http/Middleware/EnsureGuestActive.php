<?php

namespace App\Http\Middleware;

use App\Exceptions\ApiException;
use App\Models\BlockedContact;
use App\Models\Guest;
use App\Support\Settings;
use Closure;
use Illuminate\Http\Request;
use Symfony\Component\HttpFoundation\Response;

/**
 * `guest.active`: the token must belong to a passenger (guest) and the
 * phone/device must not be blocked. Re-checked on every request.
 */
class EnsureGuestActive
{
    public function handle(Request $request, Closure $next): Response
    {
        $guest = $request->user();

        if (! $guest instanceof Guest || ! $guest->tokenCan('guest')) {
            throw new ApiException('This endpoint is for passengers.', 'FORBIDDEN', 403);
        }

        if ($guest->isTemporarilyBlocked() || BlockedContact::isBlocked($guest->phone, $guest->device_uuid)) {
            throw self::blocked();
        }

        if ($guest->last_seen_at === null || $guest->last_seen_at->lt(now()->subMinutes(5))) {
            $guest->forceFill(['last_seen_at' => now()])->saveQuietly();
        }

        return $next($request);
    }

    public static function blocked(): ApiException
    {
        $hotline = Settings::string('lgu_hotline');
        $contact = $hotline !== '' && $hotline !== 'TODO' ? " Please contact the LGU of Mabinay at {$hotline}." : ' Please contact the LGU of Mabinay.';

        return new ApiException('Booking is blocked for this phone or device.'.$contact, 'BLOCKED', 403);
    }
}
