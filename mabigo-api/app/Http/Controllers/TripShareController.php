<?php

namespace App\Http\Controllers;

use App\Http\Resources\DriverCardResource;
use App\Models\Ride;
use App\Services\Rides\EtaCalculator;
use Illuminate\Http\JsonResponse;
use Illuminate\View\View;

/**
 * Share-trip page (Prompts 05 + 10): a passenger sends /t/{token} to family.
 * Shows driver, plate and live position until the ride ends; then the
 * position is no longer shared.
 */
class TripShareController extends Controller
{
    public function show(string $token): View
    {
        $ride = $this->ride($token);

        return view('share.trip', ['ride' => $ride, 'driver' => $ride->driver]);
    }

    public function status(string $token, EtaCalculator $eta): JsonResponse
    {
        $ride = $this->ride($token);
        $live = $ride->status->hasDriver();
        $driver = $ride->driver;

        return response()->json([
            'code' => $ride->code,
            'status' => $ride->status->value,
            'status_label' => $ride->status->label(),
            'ended' => $ride->status->isFinal(),
            'vehicle_type' => $ride->vehicle_type->value,
            'pickup' => $ride->pickup->toArray(),
            'dropoff' => $ride->dropoff->toArray(),
            'driver' => $driver && $live ? collect(DriverCardResource::make($driver)->resolve())->except('phone')->all() : null,
            'driver_location' => $driver && $live && ! $driver->location->isZero() ? [
                'lat' => $driver->location->lat,
                'lng' => $driver->location->lng,
                'age_seconds' => $driver->location_at ? (int) $driver->location_at->diffInSeconds(now(), true) : null,
            ] : null,
            'eta_minutes' => $live ? $eta->minutes($ride, $driver) : null,
        ])->header('Cache-Control', 'no-store');
    }

    private function ride(string $token): Ride
    {
        abort_unless(preg_match('/^[A-Za-z0-9]{32}$/', $token) === 1, 404);

        return Ride::query()->with(['driver.user'])->where('share_token', $token)->firstOrFail();
    }
}
