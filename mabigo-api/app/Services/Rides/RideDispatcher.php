<?php

namespace App\Services\Rides;

use App\Enums\OfferResponse;
use App\Enums\RideStatus;
use App\Events\RideOfferClosed;
use App\Events\RideOffered;
use App\Exceptions\ApiException;
use App\Models\Driver;
use App\Models\Ride;
use App\Models\RideOffer;
use App\Services\Notify;
use App\Support\Realtime;
use App\Support\Settings;
use Illuminate\Support\Facades\DB;

/**
 * Matching (Prompt 05):
 *  - offer the ride to the nearest N available drivers within the radius
 *  - offers time out after 20 s; after 30 s without an accept the radius
 *    doubles and the next N drivers get it; after 3 minutes the ride expires
 *  - first driver to accept wins through one conditional UPDATE
 */
class RideDispatcher
{
    public const MAX_RADIUS_KM = 20.0;

    public const ACCEPT_GRACE_SECONDS = 5;

    public function __construct(private readonly RideStateMachine $machine) {}

    /** Offer the ride to the next batch of drivers. Returns how many were offered. */
    public function dispatchRound(Ride $ride, ?int $round = null): int
    {
        $round ??= $ride->dispatch_round;
        $radius = min(self::MAX_RADIUS_KM, Settings::float('search_radius_km') * (int) config('mabigo.dispatch.radius_multiplier', 2) ** $round);
        $alreadyOffered = $ride->offers()->pluck('driver_id');

        $drivers = Driver::query()
            ->available($ride->vehicle_type)
            ->nearest($ride->pickup->lat, $ride->pickup->lng, $radius)
            ->whereNotIn('drivers.id', $alreadyOffered)
            ->limit(Settings::int('max_drivers_offered'))
            ->get();

        $now = now();
        $sent = [];

        foreach ($drivers as $driver) {
            $created = RideOffer::query()->insertOrIgnore([
                'ride_id' => $ride->id,
                'driver_id' => $driver->id,
                'distance_km' => round($driver->distance_m / 1000, 2),
                'sent_at' => $now,
                'response' => OfferResponse::Pending->value,
            ]);

            if ($created) {
                $sent[] = $driver;
            }
        }

        $ride->forceFill([
            'dispatch_round' => $round,
            'search_radius_km' => $radius,
            'last_dispatched_at' => $now,
        ])->save();

        foreach ($sent as $driver) {
            $payload = $this->offerPayload($ride, $driver, round($driver->distance_m / 1000, 2), $now);
            Realtime::send(new RideOffered($driver->id, $payload));
            Notify::pushToDriver($driver, 'RideOffered', [
                'ride_id' => $ride->id,
                'expires_at' => $payload['expires_at'],
            ], 'New booking', 'Pickup '.number_format($payload['distance_to_pickup_km'], 1).' km away. Tap to view.');
        }

        return count($sent);
    }

    /**
     * Called every few seconds by the scheduler (mabigo:dispatch-tick):
     * expires old offers, escalates, and expires rides nobody took.
     *
     * @return array{expired_rides: int, escalated: int, expired_offers: int}
     */
    public function tick(): array
    {
        $stats = ['expired_rides' => 0, 'escalated' => 0, 'expired_offers' => 0];
        $offerTimeout = Settings::int('offer_timeout_seconds');
        $escalateAfter = Settings::int('escalate_after_seconds');
        $expireMinutes = Settings::int('ride_expire_minutes');

        // 1. Offers nobody answered in time.
        $stale = RideOffer::query()
            ->where('response', OfferResponse::Pending->value)
            ->where('sent_at', '<', now()->subSeconds($offerTimeout))
            ->get();
        foreach ($stale as $offer) {
            $offer->update(['response' => OfferResponse::Expired, 'responded_at' => now()]);
            Realtime::send(new RideOfferClosed($offer->driver_id, $offer->ride_id, 'expired'));
            $stats['expired_offers']++;
        }

        // 2. Searching rides: expire or escalate.
        Ride::query()->where('status', RideStatus::Searching->value)->each(function (Ride $ride) use (&$stats, $escalateAfter, $expireMinutes) {
            if ($ride->created_at->lte(now()->subMinutes($expireMinutes))) {
                try {
                    $this->machine->transition($ride, RideStatus::Expired, ['cancelled_by' => 'system', 'cancel_reason' => 'No driver accepted in time']);
                    $stats['expired_rides']++;
                } catch (ApiException) {
                    // accepted at the same moment; fine
                }

                return;
            }

            if ($ride->last_dispatched_at === null) {
                $this->dispatchRound($ride, 0); // booking dispatch failed or never ran
                $stats['escalated']++;
            } elseif ($ride->last_dispatched_at->lte(now()->subSeconds($escalateAfter))) {
                $this->dispatchRound($ride, $ride->dispatch_round + 1); // widen radius x2, next drivers
                $stats['escalated']++;
            }
        });

        return $stats;
    }

    /**
     * Atomic accept: exactly one driver wins.
     * 409 ALREADY_TAKEN when another driver was first.
     */
    public function accept(Ride $ride, Driver $driver): Ride
    {
        $offer = RideOffer::query()->where('ride_id', $ride->id)->where('driver_id', $driver->id)->first();

        if ($offer === null) {
            throw new ApiException('This booking was not offered to you.', 'NOT_OFFERED', 403);
        }

        if ($offer->response === OfferResponse::Taken || ($offer->response !== OfferResponse::Pending && $ride->fresh()->status !== RideStatus::Searching)) {
            throw new ApiException('Already taken by another driver.', 'ALREADY_TAKEN', 409);
        }

        if ($offer->response !== OfferResponse::Pending
            || $offer->sent_at->lt(now()->subSeconds(Settings::int('offer_timeout_seconds') + self::ACCEPT_GRACE_SECONDS))) {
            $offer->update(['response' => OfferResponse::Expired, 'responded_at' => now()]);

            throw new ApiException('This offer has expired.', 'OFFER_EXPIRED', 409);
        }

        $now = now();

        try {
            DB::transaction(function () use ($ride, $driver, $now) {
                $driverFree = DB::update(
                    'UPDATE drivers SET on_ride = 1, updated_at = ? WHERE id = ? AND on_ride = 0',
                    [$now, $driver->id],
                );

                if ($driverFree === 0) {
                    throw new ApiException('You already have an active ride.', 'DRIVER_BUSY', 409);
                }

                // The single atomic statement from Prompt 05.
                $won = DB::update(
                    "UPDATE rides SET driver_id = ?, status = 'accepted', accepted_at = ?, updated_at = ? WHERE id = ? AND status = 'searching'",
                    [$driver->id, $now, $now, $ride->id],
                );

                if ($won === 0) {
                    throw new ApiException('Already taken by another driver.', 'ALREADY_TAKEN', 409);
                }

                RideOffer::query()->where('ride_id', $ride->id)->where('driver_id', $driver->id)
                    ->update(['response' => OfferResponse::Accepted->value, 'responded_at' => $now]);
            });
        } catch (ApiException $e) {
            if ($e->errorCode === 'ALREADY_TAKEN') {
                $offer->update(['response' => OfferResponse::Taken, 'responded_at' => $now]);
            }

            throw $e;
        }

        // Everyone else who was offered this ride: "Already taken".
        $others = RideOffer::query()->where('ride_id', $ride->id)->where('driver_id', '!=', $driver->id)
            ->where('response', OfferResponse::Pending->value)->pluck('driver_id');
        RideOffer::query()->where('ride_id', $ride->id)->whereIn('driver_id', $others)
            ->update(['response' => OfferResponse::Taken->value, 'responded_at' => $now]);
        foreach ($others as $otherId) {
            Realtime::send(new RideOfferClosed($otherId, $ride->id, 'taken'));
        }

        $ride = $ride->fresh(['driver.user', 'guest']);
        $this->machine->announce($ride);

        return $ride;
    }

    public function decline(Ride $ride, Driver $driver): void
    {
        $updated = RideOffer::query()->where('ride_id', $ride->id)->where('driver_id', $driver->id)
            ->where('response', OfferResponse::Pending->value)
            ->update(['response' => OfferResponse::Declined->value, 'responded_at' => now()]);

        if ($updated === 0) {
            throw new ApiException('There is no open offer for this ride.', 'NOT_OFFERED', 409);
        }

        // Everyone declined: offer the next drivers right away.
        $ride->refresh();
        if ($ride->status === RideStatus::Searching && ! $ride->offers()->where('response', OfferResponse::Pending->value)->exists()) {
            $this->dispatchRound($ride, $ride->dispatch_round + 1);
        }
    }

    /** @return array<string, mixed> */
    public function offerPayload(Ride $ride, Driver $driver, float $distanceKm, $sentAt): array
    {
        $ride->loadMissing(['dropoffPlace', 'dropoffBarangay']);

        return [
            'ride_id' => $ride->id,
            'code' => $ride->code,
            'vehicle_type' => $ride->vehicle_type->value,
            'pickup' => $ride->pickup->toArray() + ['address' => $ride->pickup_address, 'details' => $ride->pickup_details],
            'dropoff' => $ride->dropoff->toArray() + [
                'label' => $ride->dropoffPlace?->name ?? $ride->dropoffBarangay?->name,
                'details' => $ride->dropoff_details,
            ],
            'passenger_count' => $ride->passenger_count,
            'note' => $ride->note,
            'distance_to_pickup_km' => $distanceKm,
            'est_distance_km' => $ride->est_distance_km,
            'fare_estimate' => $ride->fare_estimate,
            'offered_at' => $sentAt->toIso8601String(),
            'expires_at' => $sentAt->copy()->addSeconds(Settings::int('offer_timeout_seconds'))->toIso8601String(),
            'timeout_seconds' => Settings::int('offer_timeout_seconds'),
        ];
    }
}
