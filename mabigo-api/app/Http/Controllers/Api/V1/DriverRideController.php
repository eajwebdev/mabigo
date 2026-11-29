<?php

namespace App\Http\Controllers\Api\V1;

use App\Enums\OfferResponse;
use App\Enums\RideStatus;
use App\Exceptions\ApiException;
use App\Http\Controllers\Controller;
use App\Http\Resources\RideResource;
use App\Models\Driver;
use App\Models\Ride;
use App\Models\RideOffer;
use App\Services\LocationIngestService;
use App\Services\Rides\RideDispatcher;
use App\Services\Rides\RideSafetyService;
use App\Services\Rides\RideStateMachine;
use App\Support\Settings;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;
use Illuminate\Http\Resources\Json\AnonymousResourceCollection;

/** Approved-driver endpoints: offers, accept/decline, trip steps, location batches. */
class DriverRideController extends Controller
{
    public function __construct(
        private readonly RideDispatcher $dispatcher,
        private readonly RideStateMachine $machine,
    ) {}

    /** POST /driver/location { points: [ {lat,lng,accuracy,speed,bearing,recorded_at} ], sent_at? } */
    public function location(Request $request, LocationIngestService $ingest): JsonResponse
    {
        $data = $request->validate([
            'points' => ['required', 'array', 'min:1', 'max:'.LocationIngestService::MAX_POINTS],
            'points.*.lat' => ['required', 'numeric'],
            'points.*.lng' => ['required', 'numeric'],
            'points.*.accuracy' => ['nullable', 'numeric', 'min:0'],
            'points.*.speed' => ['nullable', 'numeric'],
            'points.*.bearing' => ['nullable', 'numeric'],
            'points.*.recorded_at' => ['required'],
            'sent_at' => ['nullable'],
        ]);

        $driver = $this->driver($request);
        $result = $ingest->ingest($driver, $data['points'], $data['sent_at'] ?? null);
        $driver->refresh();

        return response()->json($result + [
            'is_online' => $driver->is_online,
            'on_ride' => $driver->on_ride,
            'active_ride_id' => $driver->on_ride ? $driver->activeRide()?->id : null,
            // Tells the app which tracking interval to use (Brief 3.3).
            'tracking' => $driver->on_ride
                ? ['interval_seconds' => config('mabigo.tracking.trip_interval_seconds'), 'min_distance_m' => config('mabigo.tracking.trip_min_distance_m')]
                : ['interval_seconds' => config('mabigo.tracking.idle_interval_seconds'), 'min_distance_m' => config('mabigo.tracking.idle_min_distance_m')],
        ]);
    }

    /** GET /driver/offers/current: pending offer (fallback when push/socket was missed). */
    public function currentOffer(Request $request): JsonResponse
    {
        $driver = $this->driver($request);
        $offer = RideOffer::query()->with('ride')
            ->where('driver_id', $driver->id)
            ->where('response', OfferResponse::Pending->value)
            ->where('sent_at', '>=', now()->subSeconds(Settings::int('offer_timeout_seconds')))
            ->whereHas('ride', fn ($q) => $q->where('status', RideStatus::Searching->value))
            ->latest('sent_at')
            ->first();

        return response()->json([
            'data' => $offer ? $this->dispatcher->offerPayload($offer->ride, $driver, (float) $offer->distance_km, $offer->sent_at) : null,
        ]);
    }

    /** POST /rides/{ride}/accept */
    public function accept(Request $request, Ride $ride): RideResource
    {
        $driver = $this->driver($request);

        if (! $driver->is_online) {
            throw new ApiException('Go online first.', 'NOT_ONLINE', 409);
        }

        return RideResource::make($this->dispatcher->accept($ride, $driver));
    }

    /** POST /rides/{ride}/decline */
    public function decline(Request $request, Ride $ride): JsonResponse
    {
        $this->dispatcher->decline($ride, $this->driver($request));

        return response()->json(['message' => 'Declined.']);
    }

    /** POST /rides/{ride}/arrived */
    public function arrived(Request $request, Ride $ride): RideResource
    {
        return $this->step($request, $ride, RideStatus::Arrived);
    }

    /** POST /rides/{ride}/start */
    public function start(Request $request, Ride $ride): RideResource
    {
        return $this->step($request, $ride, RideStatus::OnTrip);
    }

    /** POST /rides/{ride}/complete */
    public function complete(Request $request, Ride $ride): RideResource
    {
        return $this->step($request, $ride, RideStatus::Completed);
    }

    /** POST /rides/{ride}/no-show (5 minutes after arrived) */
    public function noShow(Request $request, Ride $ride, RideSafetyService $safety): RideResource
    {
        $this->assigned($request, $ride);

        return RideResource::make($safety->markNoShow($ride, $this->driver($request), $request->input('details')));
    }

    /** GET /driver/rides/active */
    public function active(Request $request): JsonResponse
    {
        $ride = $this->driver($request)->activeRide();

        return response()->json(['data' => $ride ? RideResource::make($ride->load(['guest', 'dropoffPlace', 'dropoffBarangay']))->resolve() : null]);
    }

    /** GET /driver/rides: trip history */
    public function history(Request $request): AnonymousResourceCollection
    {
        return RideResource::collection(
            Ride::query()->where('driver_id', $this->driver($request)->id)->with(['guest', 'dropoffPlace', 'dropoffBarangay', 'rating'])->latest('id')->paginate(20)
        );
    }

    /** GET /driver/stats: home screen numbers */
    public function stats(Request $request): JsonResponse
    {
        $driver = $this->driver($request);
        $today = Ride::query()->where('driver_id', $driver->id)->where('status', RideStatus::Completed->value)->whereDate('completed_at', today());

        return response()->json([
            'trips_today' => (clone $today)->count(),
            'fares_today' => round((float) (clone $today)->sum('fare_estimate'), 2),
            'trips_total' => Ride::query()->where('driver_id', $driver->id)->where('status', RideStatus::Completed->value)->count(),
            'rating_avg' => round((float) $driver->rating_avg, 2),
            'rating_count' => (int) $driver->rating_count,
            'license_expires_at' => $driver->license_expires_at?->toDateString(),
            'license_days_left' => $driver->license_expires_at ? (int) today()->diffInDays($driver->license_expires_at, false) : null,
        ]);
    }

    private function step(Request $request, Ride $ride, RideStatus $to): RideResource
    {
        $this->assigned($request, $ride);

        return RideResource::make($this->machine->transition($ride, $to)->fresh(['guest', 'driver.user', 'dropoffPlace', 'dropoffBarangay']));
    }

    private function assigned(Request $request, Ride $ride): void
    {
        if ($ride->driver_id !== $this->driver($request)->id) {
            throw new ApiException('This ride is not assigned to you.', 'NOT_RIDE_PARTY', 403);
        }
    }

    private function driver(Request $request): Driver
    {
        // Always fresh: on_ride / is_online change between requests.
        return $request->user()->driver()->firstOrFail();
    }
}
