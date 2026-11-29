<?php

namespace App\Notifications;

use App\Models\Driver;
use Illuminate\Notifications\Notification;

/** Admin bell: a driver is waiting for approval. */
class DriverSubmittedNotification extends Notification
{
    public function __construct(public readonly Driver $driver) {}

    /** @return list<string> */
    public function via(object $notifiable): array
    {
        return ['database'];
    }

    /** @return array<string, mixed> */
    public function toArray(object $notifiable): array
    {
        return [
            'type' => 'driver_submitted',
            'driver_id' => $this->driver->id,
            'name' => $this->driver->displayName(),
            'vehicle_type' => $this->driver->vehicle_type?->value,
            'message' => $this->driver->displayName().' submitted documents for approval.',
        ];
    }
}
