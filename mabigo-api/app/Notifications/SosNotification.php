<?php

namespace App\Notifications;

use App\Models\SosAlert;
use Illuminate\Notifications\Notification;

class SosNotification extends Notification
{
    public function __construct(public readonly SosAlert $alert) {}

    /** @return list<string> */
    public function via(object $notifiable): array
    {
        return ['database'];
    }

    /** @return array<string, mixed> */
    public function toArray(object $notifiable): array
    {
        return [
            'type' => 'sos',
            'sos_id' => $this->alert->id,
            'ride_id' => $this->alert->ride_id,
            'raised_by' => $this->alert->raised_by->value,
            'message' => 'SOS from '.$this->alert->raised_by->value.' on ride '.$this->alert->ride?->code,
        ];
    }
}
