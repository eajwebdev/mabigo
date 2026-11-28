<?php

namespace App\Notifications;

use App\Models\Driver;
use Illuminate\Notifications\Notification;

/** A driver on an active ride stopped sending locations for 3 minutes. */
class DriverStaleNotification extends Notification
{
    public function __construct(public readonly Driver $driver, public readonly ?int $rideId) {}

    /** @return list<string> */
    public function via(object $notifiable): array
    {
        return ['database'];
    }

    /** @return array<string, mixed> */
    public function toArray(object $notifiable): array
    {
        return [
            'type' => 'driver_stale',
            'driver_id' => $this->driver->id,
            'ride_id' => $this->rideId,
            'message' => $this->driver->displayName().' stopped sharing location during a ride.',
        ];
    }
}
