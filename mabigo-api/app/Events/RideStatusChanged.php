<?php

namespace App\Events;

use App\Http\Resources\DriverCardResource;
use App\Models\Ride;
use Illuminate\Broadcasting\InteractsWithSockets;
use Illuminate\Broadcasting\PrivateChannel;
use Illuminate\Contracts\Broadcasting\ShouldBroadcastNow;
use Illuminate\Foundation\Events\Dispatchable;

/** Every ride status change, to the ride's passenger + driver and the admin panel. */
class RideStatusChanged implements ShouldBroadcastNow
{
    use Dispatchable, InteractsWithSockets;

    public function __construct(public readonly Ride $ride) {}

    public function broadcastOn(): array
    {
        return [new PrivateChannel('ride.'.$this->ride->id), new PrivateChannel('admin')];
    }

    public function broadcastAs(): string
    {
        return 'RideStatusChanged';
    }

    public function broadcastWith(): array
    {
        $driver = $this->ride->driver;

        return [
            'ride_id' => $this->ride->id,
            'code' => $this->ride->code,
            'status' => $this->ride->status->value,
            'status_label' => $this->ride->status->label(),
            'cancelled_by' => $this->ride->cancelled_by?->value,
            'cancel_reason' => $this->ride->cancel_reason,
            'driver' => $driver ? DriverCardResource::make($driver)->resolve() : null,
            'at' => now()->toIso8601String(),
        ];
    }
}
