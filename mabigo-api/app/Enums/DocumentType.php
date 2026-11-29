<?php

namespace App\Enums;

use App\Enums\Concerns\HasValues;

enum DocumentType: string
{
    use HasValues;

    case LicenseFront = 'license_front';
    case LicenseBack = 'license_back';
    case SelfieWithLicense = 'selfie_with_license';
    case VehiclePhoto = 'vehicle_photo';
    case OrCr = 'or_cr';
    case LguPermit = 'lgu_permit';
    case ProfilePhoto = 'profile_photo';

    public function label(): string
    {
        return match ($this) {
            self::LicenseFront => 'License front',
            self::LicenseBack => 'License back',
            self::SelfieWithLicense => 'Selfie holding license',
            self::VehiclePhoto => 'Vehicle with plate',
            self::OrCr => 'OR/CR',
            self::LguPermit => 'LGU permit',
            self::ProfilePhoto => 'Profile photo',
        };
    }

    /** Re-uploading these after approval sends the driver back to pending. */
    public function isLicenseDocument(): bool
    {
        return in_array($this, [self::LicenseFront, self::LicenseBack, self::SelfieWithLicense], true);
    }

    /**
     * Documents a driver must upload before submitting (Brief 3.2).
     *
     * @return list<self>
     */
    public static function requiredFor(?VehicleType $vehicle, bool $requireLguPermit): array
    {
        $types = [self::LicenseFront, self::LicenseBack, self::SelfieWithLicense, self::VehiclePhoto, self::ProfilePhoto];

        if ($vehicle === VehicleType::HabalHabal) {
            $types[] = self::OrCr;
        }

        if ($requireLguPermit) {
            $types[] = self::LguPermit;
        }

        return $types;
    }
}
