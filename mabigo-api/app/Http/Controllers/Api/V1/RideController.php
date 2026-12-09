<?php

namespace App\Http\Controllers\Api\V1;

use App\Enums\CancelledBy;
use App\Enums\Party;
use App\Enums\ReportType;
use App\Enums\RideStatus;
use App\Enums\VehicleType;
use App\Exceptions\ApiException;
use App\Http\Controllers\Controller;
use App\Http\Middleware\EnsureGuestActive;
use App\Http\Resources\RideResource;
use App\Models\Barangay;
use App\Models\BlockedContact;
use App\Models\Guest;
use App\Models\Place;
use App\Models\Ride;
use App\Models\User;
use App\Services\Rides\FareCalculator;
use App\Services\Rides\RideDispatcher;
use App\Services\Rides\RideSafetyService;
use App\Services\Rides\RideStateMachine;
use App\Support\Geo\BoundingBox;
use App\Support\Geo\Point;
use App\Support\Settings;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;
use Illuminate\Http\Resources\Json\AnonymousResourceCollection;
use Illuminate\Support\Facades\DB;
use Illuminate\Support\Facades\RateLimiter;
use Illuminate\Validation\Rule;

/** Passenger booking + endpoints shared by the ride's passenger and driver. */
class RideController extends Controller
{
    public function __construct(
        private readonly RideStateMachine $machine,
        private readonly RideSafetyService $safety,
    ) {}

    /** POST /rides (guest) */
    public function store(Request $request, FareCalculator $fares, RideDispatcher $dispatcher): JsonResponse
    {
        /** @var Guest $guest */
        $guest = $request->user();

        // Brief 3.1: 5 booking attempts per 10 minutes per device.
        $key = 'book:'.$guest->device_uuid;
        if (RateLimiter::tooManyAttempts($key, Settings::int('guest_booking_attempts'))) {
            throw new ApiException('Too many booking attempts. Please wait a few minutes.', 'TOO_MANY_BOOKINGS', 429, headers: ['Retry-After' => (string) RateLimiter::availableIn($key)]);
        }
        RateLimiter::hit($key, Settings::int('guest_booking_attempts_window_minutes') * 60);

        $data = $request->validate([
            'vehicle_type' => ['required', Rule::enum(VehicleType::class)],
            'pickup_lat' => ['required', 'numeric', 'between:-90,90'],
            'pickup_lng' => ['required', 'numeric', 'between:-180,180'],
            'pickup_address' => ['nullable', 'string', 'max:255'],
            'pickup_details' => ['nullable', 'string', 'max:255'],
            'dropoff_lat' => ['nullable', 'required_with:dropoff_lng', 'numeric', 'between:-90,90'],
            'dropoff_lng' => ['nullable', 'required_with:dropoff_lat', 'numeric', 'between:-180,180'],
            'dropoff_place_id' => ['nullable', 'integer', Rule::exists('places', 'id')->where('is_active', true)],
            'dropoff_barangay_id' => ['nullable', 'integer', Rule::exists('barangays', 'id')->where('is_active', true)],
            'dropoff_details' => ['nullable', 'string', 'max:255'],
            'passenger_count' => ['required', 'integer', 'min:1'],
            'note' => ['nullable', 'string', 'max:255'],
        ]);

        $type = VehicleType::from($data['vehicle_type']);
        $max = Settings::maxPassengers($type);
        if ($data['passenger_count'] > $max) {
            throw new ApiException("A {$type->label()} can take at most {$max} passenger(s).", 'TOO_MANY_PASSENGERS', 422, [
                'passenger_count' => ["Maximum {$max} for {$type->label()}."],
            ]);
        }

        $pickup = Point::make($data['pickup_lat'], $data['pickup_lng']);
        $area = Settings::serviceArea();
        if (! (new BoundingBox($area['south'], $area['west'], $area['north'], $area['east']))->contains($pickup)) {
            throw new ApiException('MabiGo is only available inside Mabinay for now.', 'OUTSIDE_SERVICE_AREA', 422, [
                'pickup' => ['The pickup point is outside the Mabinay service area.'],
            ]);
        }

        [$dropoff, $placeId, $barangayId] = $this->resolveDropoff($data);

        $ride = DB::transaction(function () use ($guest, $data, $type, $pickup, $dropoff, $placeId, $barangayId, $fares) {
            // Brief 3.1: one active booking per guest / device / phone.
            $guestIds = Guest::query()->where('phone', $guest->phone)->orWhere('id', $guest->id)->lockForUpdate()->pluck('id');
            if (Ride::query()->whereIn('guest_id', $guestIds)->active()->exists()) {
                throw new ApiException('You already have an active booking.', 'ACTIVE_RIDE_EXISTS', 409);
            }

            $estimate = $fares->estimate($type, $pickup, $dropoff);

            return Ride::query()->create([
                'guest_id' => $guest->id,
                'vehicle_type' => $type,
                'status' => RideStatus::Searching,
                'pickup' => $pickup,
                'pickup_address' => $data['pickup_address'] ?? null,
                'pickup_details' => $data['pickup_details'] ?? null,
                'dropoff' => $dropoff,
                'dropoff_place_id' => $placeId,
                'dropoff_barangay_id' => $barangayId,
                'dropoff_details' => $data['dropoff_details'] ?? null,
                'passenger_count' => $data['passenger_count'],
                'note' => $data['note'] ?? null,
                'est_distance_km' => $estimate['distance_km'],
                'fare_estimate' => $estimate['fare'],
            ]);
        });

        $offered = $dispatcher->dispatchRound($ride, 0);

        return RideResource::make($ride->fresh(['dropoffPlace', 'dropoffBarangay']))
            ->additional(['meta' => ['drivers_offered' => $offered]])
            ->response()
            ->setStatusCode(201);
    }

    /** GET /rides (guest): rides booked on this device. */
    public function index(Request $request): AnonymousResourceCollection
    {
        return RideResource::collection(
            Ride::query()->where('guest_id', $request->user()->id)->with(['driver.user', 'dropoffPlace', 'dropoffBarangay', 'rating'])
                ->latest('id')->paginate(20)
        );
    }

    /** GET /rides/active (guest) */
    public function active(Request $request): JsonResponse
    {
        $ride = Ride::query()->where('guest_id', $request->user()->id)->active()->latest('id')->first();

        return response()->json(['data' => $ride ? RideResource::make($ride->load(['driver.user', 'dropoffPlace', 'dropoffBarangay']))->resolve() : null]);
    }

    /** GET /rides/{ride} (passenger or driver of the ride) */
    public function show(Request $request, Ride $ride): RideResource
    {
        $this->party($request, $ride, allowOffered: true);

        return RideResource::make($ride->load(['driver.user', 'guest', 'dropoffPlace', 'dropoffBarangay', 'rating']));
    }

    /** POST /rides/{ride}/cancel { reason } */
    public function cancel(Request $request, Ride $ride): RideResource
    {
        $party = $this->party($request, $ride);
        $data = $request->validate(['reason' => [$party === Party::Driver ? 'required' : 'nullable', 'string', 'max:255']]);

        $ride = $this->machine->transition($ride, RideStatus::Cancelled, [
            'cancelled_by' => $party === Party::Guest ? CancelledBy::Guest : CancelledBy::Driver,
            'cancel_reason' => $data['reason'] ?? null,
        ]);

        return RideResource::make($ride->fresh(['driver.user', 'guest']));
    }

    /** POST /rides/{ride}/rate { score, comment } (guest) */
    public function rate(Request $request, Ride $ride): JsonResponse
    {
        $this->party($request, $ride, guestOnly: true);
        $data = $request->validate([
            'score' => ['required', 'integer', 'between:1,5'],
            'comment' => ['nullable', 'string', 'max:500'],
        ]);

        $this->safety->rate($ride, $request->user(), $data['score'], $data['comment'] ?? null);

        return response()->json(['message' => 'Salamat! Thank you for rating.'], 201);
    }

    /** POST /rides/{ride}/sos { lat, lng } */
    public function sos(Request $request, Ride $ride): JsonResponse
    {
        $party = $this->party($request, $ride);
        $data = $request->validate([
            'lat' => ['required', 'numeric', 'between:-90,90'],
            'lng' => ['required', 'numeric', 'between:-180,180'],
        ]);

        $alert = $this->safety->sos($ride, $party, Point::make($data['lat'], $data['lng']));
        $hotline = Settings::string('lgu_hotline');

        return response()->json([
            'sos_id' => $alert->id,
            'message' => 'Help is on the way. The LGU has been alerted.',
            'lgu_hotline' => $hotline === 'TODO' ? null : $hotline,
            'emergency_number' => Settings::string('emergency_number'),
        ], 201);
    }

    /** POST /rides/{ride}/report { type, details } (driver no_show uses the no-show rules) */
    public function report(Request $request, Ride $ride): JsonResponse
    {
        $party = $this->party($request, $ride);
        $data = $request->validate([
            'type' => ['required', Rule::enum(ReportType::class)],
            'details' => ['nullable', 'string', 'max:500'],
        ]);
        $type = ReportType::from($data['type']);

        if ($type === ReportType::NoShow) {
            if ($party !== Party::Driver) {
                throw new ApiException('Only the driver can report a no-show.', 'FORBIDDEN', 403);
            }
            $this->safety->markNoShow($ride, $request->user()->driver, $data['details'] ?? null);

            return response()->json(['message' => 'No-show recorded.', 'ride' => RideResource::make($ride->fresh())->resolve()], 201);
        }

        $this->safety->report($ride, $party, $type, $data['details'] ?? null);

        return response()->json(['message' => 'Report sent to the LGU. Salamat.'], 201);
    }

    /**
     * Who is calling about this ride? Guests must own it; drivers must be
     * assigned (or, for viewing, have been offered it).
     */
    private function party(Request $request, Ride $ride, bool $guestOnly = false, bool $allowOffered = false): Party
    {
        $user = $request->user();

        if ($user instanceof Guest && $user->tokenCan('guest')) {
            if ($user->isTemporarilyBlocked() || BlockedContact::isBlocked($user->phone, $user->device_uuid)) {
                throw EnsureGuestActive::blocked();
            }
            if ($ride->guest_id === $user->id) {
                return Party::Guest;
            }
        } elseif (! $guestOnly && $user instanceof User && $user->isDriver() && $user->tokenCan('driver') && $user->driver) {
            $driverId = $user->driver->id;
            if ($ride->driver_id === $driverId || ($allowOffered && $ride->offers()->where('driver_id', $driverId)->exists())) {
                return Party::Driver;
            }
        }

        throw new ApiException('This ride is not yours.', 'NOT_RIDE_PARTY', 403);
    }

    /** @return array{0: Point, 1: ?int, 2: ?int} */
    private function resolveDropoff(array $data): array
    {
        $placeId = $data['dropoff_place_id'] ?? null;
        $barangayId = $data['dropoff_barangay_id'] ?? null;

        if (isset($data['dropoff_lat'], $data['dropoff_lng'])) {
            $point = Point::make($data['dropoff_lat'], $data['dropoff_lng']);
        } elseif ($placeId) {
            $place = Place::query()->findOrFail($placeId);
            $point = $place->location;
            $barangayId ??= $place->barangay_id;
        } elseif ($barangayId) {
            $point = Barangay::query()->findOrFail($barangayId)->center;
        } else {
            throw new ApiException('Please choose a drop-off.', 'VALIDATION_FAILED', 422, [
                'dropoff' => ['Choose a place, a barangay, or drop a pin.'],
            ]);
        }

        $barangayId ??= Barangay::nearestTo($point)?->id;

        return [$point, $placeId, $barangayId];
    }
}
