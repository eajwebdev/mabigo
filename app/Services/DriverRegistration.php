<?php

namespace App\Services;

use App\Enums\DocumentStatus;
use App\Enums\DriverStatus;
use App\Enums\VehicleType;
use App\Models\Driver;
use App\Support\Settings;

/** What a driver still has to do before submitting for approval (Brief 3.2). */
class DriverRegistration
{
    public const MIN_AGE = 18;

    /** Fields whose change after approval sends the driver back to `pending`. */
    public const SENSITIVE_FIELDS = ['license_no', 'license_expires_at', 'plate_no', 'body_no', 'vehicle_type'];

    /**
     * @return array<string, list<string>> field => messages (empty when complete)
     */
    public function missingRequirements(Driver $driver): array
    {
        $errors = [];
        $need = function (string $field, string $message) use (&$errors) {
            $errors[$field][] = $message;
        };

        foreach ([
            'full_name' => 'Full name is required.',
            'birthdate' => 'Birthdate is required.',
            'barangay_id' => 'Home barangay is required.',
            'address' => 'Address is required.',
            'emergency_contact_name' => 'Emergency contact name is required.',
            'emergency_contact_phone' => 'Emergency contact number is required.',
            'vehicle_type' => 'Vehicle type is required.',
            'license_no' => 'Driver\'s license number is required.',
            'license_expires_at' => 'License expiry date is required.',
        ] as $field => $message) {
            if (blank($driver->getAttribute($field))) {
                $need($field, $message);
            }
        }

        if ($driver->birthdate && $driver->birthdate->gt(today()->subYears(self::MIN_AGE))) {
            $need('birthdate', 'You must be at least 18 years old.');
        }

        if ($driver->license_expires_at && $driver->license_expires_at->lte(today())) {
            $need('license_expires_at', 'Your driver\'s license is expired. Please renew it first.');
        }

        if ($driver->vehicle_type === VehicleType::HabalHabal && blank($driver->plate_no)) {
            $need('plate_no', 'Plate number is required for habal-habal.');
        }

        if ($driver->vehicle_type === VehicleType::Pedicab && blank($driver->body_no) && blank($driver->plate_no)) {
            $need('body_no', 'Body number is required for pedicab.');
        }

        if (Settings::bool('require_lgu_permit') && blank($driver->lgu_permit_no)) {
            $need('lgu_permit_no', 'LGU permit / franchise number is required.');
        }

        if ($driver->consent_tracking_at === null) {
            $need('consent_tracking', 'Please agree to location tracking while online.');
        }

        if ($driver->consent_privacy_at === null) {
            $need('consent_privacy', 'Please agree to the Data Privacy notice.');
        }

        foreach ($driver->missingDocumentTypes() as $type) {
            $need('documents.'.$type->value, 'Please upload: '.$type->label().'.');
        }

        $rejected = $driver->documents()->where('status', DocumentStatus::Rejected->value)->get();
        foreach ($rejected as $doc) {
            $need('documents.'.$doc->type->value, 'Please re-upload: '.$doc->type->label().($doc->reject_reason ? ' ('.$doc->reject_reason.')' : '').'.');
        }

        return $errors;
    }

    /**
     * After approval, editing license/plate/vehicle (or re-uploading a license
     * photo) needs a fresh review. A driver auto-suspended for an expired
     * license also goes back to review once they upload the new one.
     */
    public function needsReReview(Driver $driver, bool $licenseWasExpired = false): bool
    {
        return $driver->status === DriverStatus::Approved
            || ($driver->status === DriverStatus::Suspended && $licenseWasExpired);
    }
}
