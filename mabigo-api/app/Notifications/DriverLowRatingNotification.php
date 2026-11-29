<?php

namespace App\Notifications;

use App\Models\Driver;
use Illuminate\Notifications\Notification;

/** Prompt 10: driver below 3.5 average after 20 rated rides. */
class DriverLowRatingNotification extends Notification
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
            'type' => 'driver_low_rating',
            'driver_id' => $this->driver->id,
            'message' => $this->driver->displayName().' has a '.number_format($this->driver->rating_avg, 2).' average after '.$this->driver->rating_count.' ratings. Please review.',
        ];
    }
}
