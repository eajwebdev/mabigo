<?php

namespace App\Events;

use App\Models\Driver;
use Illuminate\Broadcasting\InteractsWithSockets;
use Illuminate\Broadcasting\PrivateChannel;
use Illuminate\Contracts\Broadcasting\ShouldBroadcast;
use Illuminate\Foundation\Events\Dispatchable;
use Illuminate\Queue\SerializesModels;

/** Admin panel: a new driver is waiting in the approval queue. */
class DriverSubmitted implements ShouldBroadcast
{
    use Dispatchable, InteractsWithSockets, SerializesModels;

    public function __construct(public readonly Driver $driver) {}

    public function broadcastOn(): array
    {
        return [new PrivateChannel('admin')];
    }

    public function broadcastAs(): string
    {
        return 'DriverSubmitted';
    }

    /** @return array<string, mixed> */
    public function broadcastWith(): array
    {
        return [
            'driver_id' => $this->driver->id,
            'name' => $this->driver->displayName(),
            'vehicle_type' => $this->driver->vehicle_type?->value,
            'submitted_at' => $this->driver->submitted_at?->toIso8601String(),
        ];
    }
}
