<?php

namespace App\Events;

use App\Enums\DriverStatus;
use App\Models\Driver;
use Illuminate\Broadcasting\InteractsWithSockets;
use Illuminate\Broadcasting\PrivateChannel;
use Illuminate\Contracts\Broadcasting\ShouldBroadcast;
use Illuminate\Foundation\Events\Dispatchable;
use Illuminate\Queue\SerializesModels;

/** Tells the driver app (and admins) that a driver's approval status changed. */
class DriverStatusChanged implements ShouldBroadcast
{
    use Dispatchable, InteractsWithSockets, SerializesModels;

    public function __construct(
        public readonly Driver $driver,
        public readonly ?DriverStatus $from,
        public readonly DriverStatus $to,
    ) {}

    public function broadcastOn(): array
    {
        return [
            new PrivateChannel('driver.'.$this->driver->id),
            new PrivateChannel('admin'),
        ];
    }

    public function broadcastAs(): string
    {
        return 'DriverStatusChanged';
    }

    /** @return array<string, mixed> */
    public function broadcastWith(): array
    {
        return [
            'driver_id' => $this->driver->id,
            'from' => $this->from?->value,
            'status' => $this->to->value,
            'reason' => $this->driver->status_reason,
        ];
    }
}
