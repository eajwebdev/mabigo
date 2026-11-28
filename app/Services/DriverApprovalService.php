<?php

namespace App\Services;

use App\Enums\DocumentStatus;
use App\Enums\DriverStatus;
use App\Events\DriverWentOffline;
use App\Exceptions\RuleViolation;
use App\Models\AuditLog;
use App\Models\Driver;
use App\Models\DriverDocument;
use App\Models\User;
use App\Support\Realtime;
use Illuminate\Support\Facades\DB;

/**
 * Admin decisions on drivers (Brief 3.2, Prompt 04). Every action writes
 * driver_status_logs (through DriverStatusService) and audit_logs, and the
 * driver is told by SMS + push.
 */
class DriverApprovalService
{
    public function __construct(private readonly DriverStatusService $statuses) {}

    public function acceptDocument(DriverDocument $document, User $admin): DriverDocument
    {
        $document->forceFill([
            'status' => DocumentStatus::Accepted,
            'reject_reason' => null,
            'reviewed_by' => $admin->id,
            'reviewed_at' => now(),
        ])->save();

        AuditLog::record('document.accepted', $document->driver, ['type' => $document->type->value], $admin->id);

        return $document;
    }

    public function rejectDocument(DriverDocument $document, User $admin, string $reason): DriverDocument
    {
        $reason = trim($reason);
        if ($reason === '') {
            throw new RuleViolation('A reason is required to reject a document.', 'REASON_REQUIRED');
        }

        $document->forceFill([
            'status' => DocumentStatus::Rejected,
            'reject_reason' => $reason,
            'reviewed_by' => $admin->id,
            'reviewed_at' => now(),
        ])->save();

        AuditLog::record('document.rejected', $document->driver, ['type' => $document->type->value, 'reason' => $reason], $admin->id);

        return $document;
    }

    /**
     * Why "Approve driver" is not allowed right now (empty = allowed).
     *
     * @return list<string>
     */
    public function approvalBlockers(Driver $driver): array
    {
        $blockers = [];

        if (! in_array($driver->status, [DriverStatus::Pending, DriverStatus::Resubmit], true)) {
            $blockers[] = 'Only drivers waiting for approval can be approved (current status: '.$driver->status->label().').';
        }

        if ($driver->license_expires_at === null || $driver->license_expires_at->lte(today())) {
            $blockers[] = 'The driver\'s license is expired or has no expiry date.';
        }

        $documents = $driver->documents()->get()->keyBy(fn ($d) => $d->type->value);
        foreach ($driver->requiredDocumentTypes() as $type) {
            $doc = $documents->get($type->value);
            if ($doc === null) {
                $blockers[] = $type->label().' is missing.';
            } elseif ($doc->status !== DocumentStatus::Accepted) {
                $blockers[] = $type->label().' is not accepted yet.';
            }
        }

        $age = $driver->birthdate?->age;
        if ($age === null || $age < DriverRegistration::MIN_AGE) {
            $blockers[] = 'The driver must be at least 18 years old.';
        }

        return $blockers;
    }

    public function approve(Driver $driver, User $admin): Driver
    {
        $blockers = $this->approvalBlockers($driver);
        if ($blockers !== []) {
            throw new RuleViolation('Cannot approve: '.implode(' ', $blockers), 'APPROVAL_BLOCKED');
        }

        $this->statuses->change($driver, DriverStatus::Approved, 'Approved by LGU', $admin);
        AuditLog::record('driver.approved', $driver, [], $admin->id);

        return $driver;
    }

    public function requestResubmit(Driver $driver, User $admin, ?string $note = null): Driver
    {
        $rejected = $driver->documents()->where('status', DocumentStatus::Rejected->value)->get();

        if ($rejected->isEmpty()) {
            throw new RuleViolation('Reject at least one document before asking the driver to resubmit.', 'NO_REJECTED_DOCUMENT');
        }

        $reason = 'Please re-upload: '.$rejected->map(fn ($d) => $d->type->label().($d->reject_reason ? " ({$d->reject_reason})" : ''))->implode(', ');
        if (filled($note)) {
            $reason .= '. '.trim($note);
        }

        $this->statuses->change($driver, DriverStatus::Resubmit, mb_substr($reason, 0, 255), $admin);
        AuditLog::record('driver.resubmit_requested', $driver, ['documents' => $rejected->map(fn ($d) => $d->type->value)->all()], $admin->id);

        return $driver;
    }

    public function reject(Driver $driver, User $admin, string $reason): Driver
    {
        $reason = trim($reason);
        if ($reason === '') {
            throw new RuleViolation('A reason is required to reject a driver.', 'REASON_REQUIRED');
        }

        $this->statuses->change($driver, DriverStatus::Rejected, $reason, $admin);
        AuditLog::record('driver.rejected', $driver, ['reason' => $reason], $admin->id);

        return $driver;
    }

    public function suspend(Driver $driver, User $admin, string $reason): Driver
    {
        $reason = trim($reason);
        if ($reason === '') {
            throw new RuleViolation('A reason is required to suspend a driver.', 'REASON_REQUIRED');
        }

        if ($driver->status !== DriverStatus::Approved) {
            throw new RuleViolation('Only approved drivers can be suspended.', 'INVALID_STATUS');
        }

        $this->statuses->change($driver, DriverStatus::Suspended, $reason, $admin);
        AuditLog::record('driver.suspended', $driver, ['reason' => $reason], $admin->id);

        return $driver;
    }

    public function reinstate(Driver $driver, User $admin, ?string $note = null): Driver
    {
        if ($driver->status !== DriverStatus::Suspended) {
            throw new RuleViolation('Only suspended drivers can be reinstated.', 'INVALID_STATUS');
        }

        if ($driver->license_expires_at === null || $driver->license_expires_at->lte(today())) {
            throw new RuleViolation('Cannot reinstate: the driver\'s license is expired. The driver must upload a new license.', 'LICENSE_EXPIRED');
        }

        $this->statuses->change($driver, DriverStatus::Approved, $note ?: 'Reinstated by LGU', $admin);
        AuditLog::record('driver.reinstated', $driver, ['note' => $note], $admin->id);

        return $driver;
    }

    public function forceOffline(Driver $driver, User $admin): Driver
    {
        DB::transaction(fn () => $driver->forceFill(['is_online' => false])->save());

        Notify::pushToDriver($driver, 'ForcedOffline', [], 'MabiGo Driver', 'An LGU admin set you offline.');
        AuditLog::record('driver.forced_offline', $driver, [], $admin->id);
        Realtime::send(new DriverWentOffline($driver, 'forced'));

        return $driver;
    }
}
