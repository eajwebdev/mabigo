<?php

namespace App\Events;

use Illuminate\Broadcasting\InteractsWithSockets;
use Illuminate\Broadcasting\PrivateChannel;
use Illuminate\Contracts\Broadcasting\ShouldBroadcastNow;
use Illuminate\Foundation\Events\Dispatchable;

/**
 * An offer a driver was looking at is no longer available.
 * reason: taken (another driver won: "Already taken"), expired, cancelled.
 * Broadcast as `RideTaken` when another driver accepted (Prompt 05).
 */
class RideOfferClosed implements ShouldBroadcastNow
{
    use Dispatchable, InteractsWithSockets;

    public function __construct(
        public readonly int $driverId,
        public readonly int $rideId,
        public readonly string $reason,
    ) {}

    public function broadcastOn(): array
    {
        return [new PrivateChannel('driver.'.$this->driverId)];
    }

    public function broadcastAs(): string
    {
        return $this->reason === 'taken' ? 'RideTaken' : 'RideOfferClosed';
    }

    public function broadcastWith(): array
    {
        return ['ride_id' => $this->rideId, 'reason' => $this->reason];
    }
}
