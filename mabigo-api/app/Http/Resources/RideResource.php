<?php

namespace App\Http\Resources;

use App\Models\Guest;
use App\Models\Ride;
use App\Services\Rides\EtaCalculator;
use App\Support\PhoneNumber;
use App\Support\Settings;
use Illuminate\Http\Request;
use Illuminate\Http\Resources\Json\JsonResource;

/**
 * One ride as the passenger or the driver sees it. Includes the driver card
 * and the driver's last known position (polling fallback when the socket is down).
 *
 * @mixin Ride
 */
class RideResource extends JsonResource
{
    public function toArray(Request $request): array
    {
        $viewerIsGuest = $request->user() instanceof Guest;
        $driver = $this->driver;
        $showDriver = $driver !== null && $this->status->hasDriver();

        return [
            'id' => $this->id,
            'code' => $this->code,
            'status' => $this->status->value,
            'status_label' => $this->status->label(),
            'vehicle_type' => $this->vehicle_type->value,
            'passenger_count' => $this->passenger_count,
            'note' => $this->note,
            'pickup' => $this->pickup->toArray() + ['address' => $this->pickup_address, 'details' => $this->pickup_details],
            'dropoff' => $this->dropoff->toArray() + [
                'place_id' => $this->dropoff_place_id,
                'barangay_id' => $this->dropoff_barangay_id,
                'label' => $this->dropoffPlace?->name ?? $this->dropoffBarangay?->name,
                'details' => $this->dropoff_details,
            ],
            'est_distance_km' => $this->est_distance_km,
            'fare_estimate' => $this->fare_estimate,
            'search_radius_km' => $this->search_radius_km,
            'share_url' => $viewerIsGuest ? $this->shareUrl() : null,
            'driver' => $driver && ($showDriver || $this->status->value === 'completed') ? DriverCardResource::make($driver)->resolve() : null,
            'driver_location' => $showDriver && ! $driver->location->isZero() ? [
                'lat' => $driver->location->lat,
                'lng' => $driver->location->lng,
                'accuracy' => $driver->location_accuracy,
                'recorded_at' => $driver->location_at?->toIso8601String(),
                'age_seconds' => $driver->location_at ? (int) $driver->location_at->diffInSeconds(now(), true) : null,
            ] : null,
            'eta_minutes' => $showDriver ? app(EtaCalculator::class)->minutes($this->resource, $driver) : null,
            'passenger' => $viewerIsGuest ? null : [
                'name' => $this->guest?->name,
                'phone' => $this->guest?->phone,
                'phone_display' => PhoneNumber::display($this->guest?->phone),
            ],
            'rating' => $this->whenLoaded('rating', fn () => $this->rating ? ['score' => $this->rating->score, 'comment' => $this->rating->comment] : null),
            'can_rate' => $viewerIsGuest && $this->status->value === 'completed' && ! $this->rating()->exists(),
            'cancelled_by' => $this->cancelled_by?->value,
            'cancel_reason' => $this->cancel_reason,
            'created_at' => $this->created_at?->toIso8601String(),
            'accepted_at' => $this->accepted_at?->toIso8601String(),
            'arrived_at' => $this->arrived_at?->toIso8601String(),
            'started_at' => $this->started_at?->toIso8601String(),
            'completed_at' => $this->completed_at?->toIso8601String(),
            'cancelled_at' => $this->cancelled_at?->toIso8601String(),
            'no_show_allowed_at' => $this->arrived_at?->copy()->addMinutes(Settings::int('no_show_wait_minutes'))->toIso8601String(),
        ];
    }
}
