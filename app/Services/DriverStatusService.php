<?php

namespace App\Services;

use App\Enums\DriverStatus;
use App\Events\DriverStatusChanged;
use App\Events\DriverSubmitted;
use App\Events\DriverWentOffline;
use App\Models\Driver;
use App\Models\DriverStatusLog;
use App\Models\User;
use App\Notifications\DriverSubmittedNotification;
use App\Support\Realtime;
use Illuminate\Support\Facades\DB;
use Illuminate\Support\Facades\Notification;

/**
 * The only place a driver's status changes (Brief 3.2): every change is
 * logged in driver_status_logs with who and why, the driver is told by
 * SMS + push, and leaving `approved` always forces the driver offline.
 */
class DriverStatusService
{
    public function change(Driver $driver, DriverStatus $to, ?string $reason = null, ?User $by = null, bool $notifyDriver = true): Driver
    {
        $from = $driver->status;
        $wasOnline = $driver->is_online;

        DB::transaction(function () use ($driver, $from, $to, $reason, $by) {
            $attributes = [
                'status' => $to,
                'status_reason' => $reason,
            ];

            if ($to === DriverStatus::Approved) {
                $attributes['approved_at'] = now();
                $attributes['approved_by'] = $by?->id;
            }

            if ($to === DriverStatus::Pending) {
                $attributes['submitted_at'] = now();
            }

            if ($to !== DriverStatus::Approved) {
                $attributes['is_online'] = false;
            }

            $driver->forceFill($attributes)->save();

            DriverStatusLog::query()->create([
                'driver_id' => $driver->id,
                'from_status' => $from?->value,
                'to_status' => $to->value,
                'reason' => $reason,
                'changed_by' => $by?->id,
            ]);
        });

        if ($to === DriverStatus::Pending) {
            $this->alertAdmins($driver);
        }

        if ($notifyDriver && $from !== $to) {
            $this->notifyDriver($driver, $to, $reason);
        }

        DriverStatusChanged::dispatch($driver->fresh(), $from, $to);

        if ($wasOnline && $to !== DriverStatus::Approved) {
            Realtime::send(new DriverWentOffline($driver, $to->value));
        }

        return $driver;
    }

    public function notifyDriver(Driver $driver, DriverStatus $status, ?string $reason): void
    {
        $message = match ($status) {
            DriverStatus::Approved => 'MabiGo: Congratulations! Your driver account is approved. Open the MabiGo Driver app and tap Go Online. Sakay na!',
            DriverStatus::Rejected => 'MabiGo: Your driver application was not approved. Reason: '.($reason ?: 'see the app').'.',
            DriverStatus::Resubmit => 'MabiGo: Please re-upload some documents in the MabiGo Driver app. '.($reason ?: ''),
            DriverStatus::Suspended => 'MabiGo: Your driver account is suspended. Reason: '.($reason ?: 'see the app').'.',
            DriverStatus::Pending => 'MabiGo: Thank you! Your documents were received and are waiting for LGU review.',
            DriverStatus::Draft => null,
        };

        if ($message === null) {
            return;
        }

        Notify::sms($driver->user?->phone, trim($message));
        Notify::pushToDriver($driver, 'DriverStatusChanged', [
            'status' => $status->value,
            'reason' => $reason,
        ], 'MabiGo Driver', $status->label());
    }

    private function alertAdmins(Driver $driver): void
    {
        $admins = User::query()->admins()->where('is_active', true)->get();

        if ($admins->isNotEmpty()) {
            Notification::send($admins, new DriverSubmittedNotification($driver));
        }

        DriverSubmitted::dispatch($driver);
    }
}
