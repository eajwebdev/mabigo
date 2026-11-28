<?php

use App\Models\User;
use Illuminate\Support\Facades\Broadcast;

/*
| Private channels only. No public channel ever carries a location.
| (ride.{rideId} is added with the rides API in Prompt 05.)
*/

// LGU admin panel: approvals queue, live map, SOS.
Broadcast::channel('admin', function ($user) {
    return $user instanceof User && $user->isAdmin() && $user->is_active;
});

// One driver's own channel: offers, status changes.
Broadcast::channel('driver.{driverId}', function ($user, int $driverId) {
    return $user instanceof User && $user->isDriver() && $user->driver?->id === $driverId;
});
