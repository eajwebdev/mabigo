<?php

namespace App\Enums;

use App\Enums\Concerns\HasValues;

/**
 * Driver approval workflow (Brief 3.2):
 * draft -> pending -> approved | rejected | resubmit;  approved <-> suspended
 */
enum DriverStatus: string
{
    use HasValues;

    case Draft = 'draft';
    case Pending = 'pending';
    case Approved = 'approved';
    case Rejected = 'rejected';
    case Resubmit = 'resubmit';
    case Suspended = 'suspended';

    public function label(): string
    {
        return match ($this) {
            self::Draft => 'Registering',
            self::Pending => 'Waiting for approval',
            self::Approved => 'Approved',
            self::Rejected => 'Rejected',
            self::Resubmit => 'Needs resubmission',
            self::Suspended => 'Suspended',
        };
    }

    /** Statuses from which a driver may submit (or resubmit) for review. */
    public function canSubmit(): bool
    {
        return in_array($this, [self::Draft, self::Resubmit, self::Rejected, self::Pending, self::Suspended], true);
    }
}
