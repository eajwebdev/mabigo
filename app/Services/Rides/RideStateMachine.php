<?php

namespace App\Services\Rides;

use App\Enums\CancelledBy;
use App\Enums\OfferResponse;
use App\Enums\RideStatus;
use App\Events\RideOfferClosed;
use App\Events\RideStatusChanged;
use App\Exceptions\ApiException;
use App\Models\Driver;
use App\Models\Ride;
use App\Services\Notify;
use App\Support\Realtime;
use Illuminate\Support\Facades\DB;

/**
 * The only place a ride's status changes (Prompt 05):
 *   searching -> accepted -> arrived -> on_trip -> completed
 *   (+ cancelled, expired, no_show)
 * Invalid transitions -> 422 INVALID_TRANSITION. Every change is broadcast on
 * private-ride.{id} (and admin) and pushed by FCM to the other party.
 */
class RideStateMachine
{
    /** @var array<string, list<string>> */
    public const TRANSITIONS = [
        'searching' => ['accepted', 'cancelled', 'expired'],
        'accepted' => ['arrived', 'cancelled'],
        'arrived' => ['on_trip', 'cancelled', 'no_show'],
        'on_trip' => ['completed'],
    ];

    public static function allowed(RideStatus $from, RideStatus $to): bool
    {
        return in_array($to->value, self::TRANSITIONS[$from->value] ?? [], true);
    }

    /**
     * @param  array<string, mixed>  $attributes  extra columns (cancel reason, cancelled_by, ...)
     */
    public function transition(Ride $ride, RideStatus $to, array $attributes = []): Ride
    {
        $ride = DB::transaction(function () use ($ride, $to, $attributes) {
            /** @var Ride $locked */
            $locked = Ride::query()->lockForUpdate()->findOrFail($ride->id);

            if (! self::allowed($locked->status, $to)) {
                throw new ApiException(
                    "A ride that is {$locked->status->label()} cannot become {$to->label()}.",
                    'INVALID_TRANSITION',
                    422,
                    ['status' => [$locked->status->value]],
                );
            }

            $now = now();
            $locked->fill($attributes);
            $locked->status = $to;

            match ($to) {
                RideStatus::Arrived => $locked->arrived_at = $now,
                RideStatus::OnTrip => $locked->started_at = $now,
                RideStatus::Completed => $locked->completed_at = $now,
                RideStatus::Cancelled, RideStatus::Expired, RideStatus::NoShow => $locked->cancelled_at = $now,
                default => null,
            };

            $locked->save();

            if ($to->isFinal()) {
                if ($locked->driver_id) {
                    Driver::query()->whereKey($locked->driver_id)->update(['on_ride' => false]);
                }

                $locked->offers()->where('response', OfferResponse::Pending->value)
                    ->update(['response' => OfferResponse::Expired->value, 'responded_at' => $now]);
            }

            return $locked;
        });

        $this->announce($ride->fresh(['driver.user', 'guest']));

        return $ride;
    }

    /** Broadcast + push the current status (also used right after an atomic accept). */
    public function announce(Ride $ride): void
    {
        Realtime::send(new RideStatusChanged($ride));

        $guest = $ride->guest;
        $driver = $ride->driver;
        $data = ['ride_id' => $ride->id, 'status' => $ride->status->value];

        match ($ride->status) {
            RideStatus::Accepted => Notify::pushToGuest($guest, 'RideAccepted', $data, 'Driver found!', ($driver?->displayName() ?? 'Your driver').' is on the way.'),
            RideStatus::Arrived => Notify::pushToGuest($guest, 'DriverArrived', $data, 'Your driver has arrived', 'Please go to the pickup point.'),
            RideStatus::OnTrip => Notify::pushToGuest($guest, 'TripStarted', $data),
            RideStatus::Completed => Notify::pushToGuest($guest, 'RideCompleted', $data, 'Salamat sa pagsakay!', 'Please pay the driver in cash and rate your ride.'),
            RideStatus::Expired => Notify::pushToGuest($guest, 'RideExpired', $data, 'No driver found', 'No driver is available right now. Please try again.'),
            RideStatus::Cancelled => $this->announceCancel($ride, $data),
            RideStatus::NoShow => Notify::pushToGuest($guest, 'RideNoShow', $data, 'Ride closed', 'The driver marked you as a no-show.'),
            default => null,
        };
    }

    /** @param array<string, mixed> $data */
    private function announceCancel(Ride $ride, array $data): void
    {
        $data['cancelled_by'] = $ride->cancelled_by?->value;

        if ($ride->cancelled_by === CancelledBy::Driver) {
            Notify::pushToGuest($ride->guest, 'RideCancelled', $data, 'Driver cancelled', 'Sorry, your driver cancelled. Please book again.');
        } elseif ($ride->driver) {
            Notify::pushToDriver($ride->driver, 'RideCancelled', $data, 'Ride cancelled', 'The passenger cancelled the ride.');
        }

        // Drivers still looking at the offer card.
        foreach ($ride->offers()->where('response', OfferResponse::Expired->value)->pluck('driver_id') as $driverId) {
            Realtime::send(new RideOfferClosed($driverId, $ride->id, 'cancelled'));
        }
    }
}
