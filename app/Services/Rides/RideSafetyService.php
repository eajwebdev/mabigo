<?php

namespace App\Services\Rides;

use App\Enums\BlockType;
use App\Enums\CancelledBy;
use App\Enums\Party;
use App\Enums\ReportType;
use App\Enums\RideStatus;
use App\Events\SosRaised;
use App\Exceptions\ApiException;
use App\Models\AuditLog;
use App\Models\BlockedContact;
use App\Models\Driver;
use App\Models\Guest;
use App\Models\Report;
use App\Models\Ride;
use App\Models\SosAlert;
use App\Models\User;
use App\Notifications\DriverLowRatingNotification;
use App\Notifications\SosNotification;
use App\Services\Notify;
use App\Support\Geo\Point;
use App\Support\Realtime;
use App\Support\Settings;
use Illuminate\Support\Facades\Notification;

/** No-shows, reports, SOS and ratings (Brief 3.1, 3.4; Prompts 05 and 10). */
class RideSafetyService
{
    public const LOW_RATING_THRESHOLD = 3.5;

    public const LOW_RATING_MIN_RIDES = 20;

    public function __construct(private readonly RideStateMachine $machine) {}

    /**
     * Driver marks a no-show: only after `arrived` + 5 minutes. 3 no-shows in
     * 30 days blocks the device + phone for 7 days.
     */
    public function markNoShow(Ride $ride, Driver $driver, ?string $details = null): Ride
    {
        $wait = (int) config('mabigo.dispatch.no_show_wait_minutes', 5);

        if ($ride->status !== RideStatus::Arrived || $ride->arrived_at === null || $ride->arrived_at->gt(now()->subMinutes($wait))) {
            throw new ApiException("You can mark a no-show {$wait} minutes after you arrived.", 'NO_SHOW_TOO_EARLY', 422);
        }

        $ride = $this->machine->transition($ride, RideStatus::NoShow, ['cancelled_by' => CancelledBy::Driver, 'cancel_reason' => 'Passenger did not show up']);

        Report::query()->create(['ride_id' => $ride->id, 'reporter' => Party::Driver, 'type' => ReportType::NoShow, 'details' => $details]);
        $this->applyNoShowPenalty($ride->guest);

        return $ride;
    }

    public function applyNoShowPenalty(Guest $guest): void
    {
        $guest->increment('no_show_count');

        $window = (int) config('mabigo.guest.no_show_window_days', 30);
        $threshold = (int) config('mabigo.guest.no_show_threshold', 3);
        $days = (int) config('mabigo.guest.no_show_block_days', 7);

        $recent = Ride::query()
            ->whereIn('guest_id', Guest::query()->where('phone', $guest->phone)->orWhere('id', $guest->id)->select('id'))
            ->where('status', RideStatus::NoShow->value)
            ->where('cancelled_at', '>=', now()->subDays($window))
            ->count();

        if ($recent < $threshold) {
            return;
        }

        $until = now()->addDays($days);
        $guest->forceFill(['blocked_until' => $until])->save();

        foreach ([[BlockType::Phone, $guest->phone], [BlockType::Device, $guest->device_uuid]] as [$type, $value]) {
            BlockedContact::query()->updateOrCreate(['type' => $type->value, 'value' => $value], [
                'reason' => "Auto-block: {$threshold} no-shows in {$window} days",
                'expires_at' => $until,
                'blocked_by' => null,
            ]);
        }

        $guest->tokens()->delete();
    }

    public function report(Ride $ride, Party $reporter, ReportType $type, ?string $details): Report
    {
        return Report::query()->create([
            'ride_id' => $ride->id,
            'reporter' => $reporter,
            'type' => $type,
            'details' => $details,
        ]);
    }

    public function sos(Ride $ride, Party $raisedBy, Point $location): SosAlert
    {
        $alert = SosAlert::query()->create([
            'ride_id' => $ride->id,
            'raised_by' => $raisedBy,
            'guest_id' => $ride->guest_id,
            'driver_id' => $ride->driver_id,
            'location' => $location,
        ]);

        Realtime::send(new SosRaised($alert));

        $who = $raisedBy === Party::Driver
            ? 'Driver '.$ride->driver?->displayName().' ('.$ride->driver?->user?->phone.')'
            : 'Passenger '.$ride->guest?->name.' ('.$ride->guest?->phone.')';
        $plate = $ride->driver?->vehicleNumber();
        $map = sprintf('https://maps.google.com/?q=%.6F,%.6F', $location->lat, $location->lng);
        $message = "MabiGo SOS: {$who}, ride {$ride->code}".($plate ? ", plate {$plate}" : '').". Location: {$map}";

        $hotline = Settings::string('lgu_hotline');
        if ($hotline !== '' && $hotline !== 'TODO') {
            Notify::sms($hotline, $message);
        }

        if ($raisedBy === Party::Driver) {
            Notify::sms($ride->driver?->emergency_contact_phone, $message);
        }

        $admins = User::query()->admins()->where('is_active', true)->get();
        if ($admins->isNotEmpty()) {
            Notification::send($admins, new SosNotification($alert));
        }

        return $alert;
    }

    public function rate(Ride $ride, Guest $guest, int $score, ?string $comment): void
    {
        if ($ride->status !== RideStatus::Completed || $ride->driver_id === null) {
            throw new ApiException('You can rate after the ride is completed.', 'NOT_COMPLETED', 422);
        }

        if ($ride->rating()->exists()) {
            throw new ApiException('You already rated this ride.', 'ALREADY_RATED', 409);
        }

        $ride->rating()->create([
            'driver_id' => $ride->driver_id,
            'guest_id' => $guest->id,
            'score' => $score,
            'comment' => $comment,
        ]);

        $driver = $ride->driver;
        $stats = $driver->ratings()->selectRaw('AVG(score) avg_score, COUNT(*) n')->first();
        $driver->forceFill(['rating_avg' => round((float) $stats->avg_score, 2), 'rating_count' => (int) $stats->n])->save();

        // Prompt 10: under 3.5 after 20 rides -> flag for admin review (once).
        if ($driver->rating_count >= self::LOW_RATING_MIN_RIDES && $driver->rating_avg < self::LOW_RATING_THRESHOLD
            && ! AuditLog::query()->where('action', 'driver.low_rating_flagged')->where('subject_id', $driver->id)->exists()) {
            AuditLog::record('driver.low_rating_flagged', $driver, ['avg' => $driver->rating_avg, 'count' => $driver->rating_count], null);
            $admins = User::query()->admins()->where('is_active', true)->get();
            if ($admins->isNotEmpty()) {
                Notification::send($admins, new DriverLowRatingNotification($driver));
            }
        }
    }
}
