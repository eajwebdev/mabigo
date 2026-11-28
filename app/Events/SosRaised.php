<?php

namespace App\Events;

use App\Models\SosAlert;
use Illuminate\Broadcasting\InteractsWithSockets;
use Illuminate\Broadcasting\PrivateChannel;
use Illuminate\Contracts\Broadcasting\ShouldBroadcastNow;
use Illuminate\Foundation\Events\Dispatchable;

/** Rings the alarm on every open admin page. */
class SosRaised implements ShouldBroadcastNow
{
    use Dispatchable, InteractsWithSockets;

    public function __construct(public readonly SosAlert $alert) {}

    public function broadcastOn(): array
    {
        return [new PrivateChannel('admin')];
    }

    public function broadcastAs(): string
    {
        return 'SosRaised';
    }

    public function broadcastWith(): array
    {
        $a = $this->alert->loadMissing(['ride', 'guest', 'driver']);

        return [
            'sos_id' => $a->id,
            'raised_by' => $a->raised_by->value,
            'name' => $a->raised_by->value === 'driver' ? $a->driver?->displayName() : $a->guest?->name,
            'ride_code' => $a->ride?->code,
            'lat' => $a->location->lat,
            'lng' => $a->location->lng,
            'at' => $a->created_at?->toIso8601String(),
        ];
    }
}
