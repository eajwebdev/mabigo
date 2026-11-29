<?php

use App\Models\Guest;
use App\Models\Ride;
use App\Models\User;
use Illuminate\Support\Facades\Broadcast;

/*
| Private channels only. No public channel ever carries a location.
| Apps authenticate at POST /api/v1/broadcasting/auth (Bearer token);
| the admin panel at /broadcasting/auth (session).
*/

// LGU admin panel: approvals queue, live map, SOS.
Broadcast::channel('admin', function ($user) {
    return $user instanceof User && $user->isAdmin() && $user->is_active;
});

// One driver's own channel: offers, "already taken", status changes.
Broadcast::channel('driver.{driverId}', function ($user, int $driverId) {
    return $user instanceof User && $user->isDriver() && $user->driver?->id === $driverId;
});

// One ride: only its passenger (guest) and its assigned driver.
Broadcast::channel('ride.{rideId}', function ($user, int $rideId) {
    $ride = Ride::query()->find($rideId);

    if ($ride === null) {
        return false;
    }

    if ($user instanceof Guest) {
        return $ride->guest_id === $user->id;
    }

    return $user instanceof User && $user->isDriver() && $ride->driver_id !== null && $ride->driver_id === $user->driver?->id;
});
