<?php

namespace App\Events;

use App\Models\Driver;
use Illuminate\Broadcasting\InteractsWithSockets;
use Illuminate\Broadcasting\PrivateChannel;
use Illuminate\Contracts\Broadcasting\ShouldBroadcastNow;
use Illuminate\Foundation\Events\Dispatchable;

/** Removes a driver from the admin Live Map and tells the driver app. */
class DriverWentOffline implements ShouldBroadcastNow
{
    use Dispatchable, InteractsWithSockets;

    public function __construct(
        public readonly Driver $driver,
        public readonly string $reason = 'offline',
    ) {}

    public function broadcastOn(): array
    {
        return [new PrivateChannel('admin'), new PrivateChannel('driver.'.$this->driver->id)];
    }

    public function broadcastAs(): string
    {
        return 'DriverWentOffline';
    }

    public function broadcastWith(): array
    {
        return ['driver_id' => $this->driver->id, 'reason' => $this->reason];
    }
}
