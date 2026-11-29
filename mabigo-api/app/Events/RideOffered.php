<?php

namespace App\Events;

use Illuminate\Broadcasting\InteractsWithSockets;
use Illuminate\Broadcasting\PrivateChannel;
use Illuminate\Contracts\Broadcasting\ShouldBroadcastNow;
use Illuminate\Foundation\Events\Dispatchable;

/** A booking offer for one driver (private-driver.{id}); also sent by FCM. */
class RideOffered implements ShouldBroadcastNow
{
    use Dispatchable, InteractsWithSockets;

    /** @param array<string, mixed> $offer */
    public function __construct(public readonly int $driverId, public readonly array $offer) {}

    public function broadcastOn(): array
    {
        return [new PrivateChannel('driver.'.$this->driverId)];
    }

    public function broadcastAs(): string
    {
        return 'RideOffered';
    }

    public function broadcastWith(): array
    {
        return $this->offer;
    }
}
