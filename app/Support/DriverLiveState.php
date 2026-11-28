<?php

namespace App\Support;

use App\Enums\OfferResponse;
use App\Models\Driver;
use App\Models\RideOffer;

/** Live map colour state: idle (green), offered (amber), on_trip (pink). */
final class DriverLiveState
{
    public const IDLE = 'idle';

    public const OFFERED = 'offered';

    public const ON_TRIP = 'on_trip';

    public static function of(Driver $driver): string
    {
        if ($driver->on_ride) {
            return self::ON_TRIP;
        }

        $offered = RideOffer::query()
            ->where('driver_id', $driver->id)
            ->where('response', OfferResponse::Pending->value)
            ->where('sent_at', '>=', now()->subSeconds(Settings::int('offer_timeout_seconds') + 5))
            ->exists();

        return $offered ? self::OFFERED : self::IDLE;
    }

    /** @return array<string, mixed> one driver as the live map needs it */
    public static function payload(Driver $driver, ?string $state = null): array
    {
        return [
            'driver_id' => $driver->id,
            'name' => $driver->displayName(),
            'vehicle_type' => $driver->vehicle_type?->value,
            'plate' => $driver->vehicleNumber(),
            'barangay_id' => $driver->barangay_id,
            'lat' => $driver->location?->lat,
            'lng' => $driver->location?->lng,
            'accuracy' => $driver->location_accuracy,
            'location_at' => $driver->location_at?->toIso8601String(),
            'state' => $state ?? self::of($driver),
            'is_online' => $driver->is_online,
        ];
    }
}
