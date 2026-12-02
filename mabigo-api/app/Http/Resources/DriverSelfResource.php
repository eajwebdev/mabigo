<?php

namespace App\Http\Resources;

use App\Enums\DocumentStatus;
use App\Enums\DriverStatus;
use App\Models\Driver;
use App\Support\PublicFile;
use App\Support\Settings;
use Illuminate\Http\Request;
use Illuminate\Http\Resources\Json\JsonResource;

/**
 * GET /driver/me: everything the driver app needs to show
 * "Waiting for approval", "Rejected: reason" or "Please re-upload: License back (blurry)".
 *
 * @mixin Driver
 */
class DriverSelfResource extends JsonResource
{
    public function toArray(Request $request): array
    {
        $documents = $this->documents()->get()->keyBy(fn ($d) => $d->type->value);
        $required = $this->requiredDocumentTypes();
        $daysToExpiry = $this->license_expires_at ? (int) today()->diffInDays($this->license_expires_at, false) : null;

        return [
            'id' => $this->id,
            'phone' => $this->user?->phone,
            'google_email' => $this->user?->google_email,
            'status' => $this->status->value,
            'status_label' => $this->status->label(),
            'status_reason' => $this->status_reason,
            'can_go_online' => $this->status === DriverStatus::Approved && ! $this->licenseExpired(),
            'is_online' => $this->is_online,
            'on_ride' => $this->on_ride,
            'submitted_at' => $this->submitted_at?->toIso8601String(),
            'approved_at' => $this->approved_at?->toIso8601String(),
            'profile' => [
                'full_name' => $this->full_name,
                'birthdate' => $this->birthdate?->toDateString(),
                'barangay_id' => $this->barangay_id,
                'barangay' => $this->barangay?->name,
                'address' => $this->address,
                'emergency_contact_name' => $this->emergency_contact_name,
                'emergency_contact_phone' => $this->emergency_contact_phone,
                'consent_tracking' => $this->consent_tracking_at !== null,
                'consent_privacy' => $this->consent_privacy_at !== null,
            ],
            'vehicle' => [
                'type' => $this->vehicle_type?->value,
                'plate_no' => $this->plate_no,
                'body_no' => $this->body_no,
                'make' => $this->vehicle_make,
                'color' => $this->vehicle_color,
            ],
            'license' => [
                'license_no' => $this->license_no,
                'expires_at' => $this->license_expires_at?->toDateString(),
                'restriction_codes' => $this->license_restriction_codes,
                'days_until_expiry' => $daysToExpiry,
                'expired' => $this->license_expires_at !== null && $this->licenseExpired(),
            ],
            'lgu_permit_no' => $this->lgu_permit_no,
            'photo_url' => PublicFile::url($this->photo_path),
            'rating_avg' => $this->rating_avg,
            'rating_count' => $this->rating_count,
            'documents' => DriverDocumentResource::collection($documents->values())->resolve(),
            'required_documents' => array_map(fn ($t) => $t->value, $required),
            'missing_documents' => array_map(fn ($t) => $t->value, $this->missingDocumentTypes()),
            'rejected_documents' => $documents->filter(fn ($d) => $d->status === DocumentStatus::Rejected)->keys()->values()->all(),
            'settings' => [
                'require_lgu_permit' => Settings::bool('require_lgu_permit'),
            ],
        ];
    }
}
