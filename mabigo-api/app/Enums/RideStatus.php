<?php

namespace App\Enums;

use App\Enums\Concerns\HasValues;

/** searching -> accepted -> arrived -> on_trip -> completed (+ cancelled, expired, no_show) */
enum RideStatus: string
{
    use HasValues;

    case Searching = 'searching';
    case Accepted = 'accepted';
    case Arrived = 'arrived';
    case OnTrip = 'on_trip';
    case Completed = 'completed';
    case Cancelled = 'cancelled';
    case Expired = 'expired';
    case NoShow = 'no_show';

    /** @return list<self> */
    public static function active(): array
    {
        return [self::Searching, self::Accepted, self::Arrived, self::OnTrip];
    }

    /** @return list<string> */
    public static function activeValues(): array
    {
        return array_map(fn (self $s) => $s->value, self::active());
    }

    public function isActive(): bool
    {
        return in_array($this, self::active(), true);
    }

    public function isFinal(): bool
    {
        return ! $this->isActive();
    }

    /** A driver is assigned and the trip is in progress. */
    public function hasDriver(): bool
    {
        return in_array($this, [self::Accepted, self::Arrived, self::OnTrip], true);
    }

    public function label(): string
    {
        return match ($this) {
            self::Searching => 'Searching',
            self::Accepted => 'Driver on the way',
            self::Arrived => 'Driver arrived',
            self::OnTrip => 'On trip',
            self::Completed => 'Completed',
            self::Cancelled => 'Cancelled',
            self::Expired => 'No driver found',
            self::NoShow => 'No-show',
        };
    }
}
