<?php

namespace App\Support;

use App\Enums\VehicleType;
use App\Models\AuditLog;
use App\Models\FareMatrix;

/**
 * Official data the LGU must enter before real passengers use MabiGo.
 * Shared by `mabigo:preflight` and the admin dashboard's "Finish setup" card.
 */
class LguSetup
{
    /** A value counts as set when it is not empty and not the seeded "TODO" placeholder. */
    public static function isReal(?string $value): bool
    {
        return ! in_array(trim((string) $value), ['', 'TODO'], true);
    }

    /**
     * @return list<array{key: string, label: string, done: bool, fix: string, href: string, action: string}>
     */
    public static function items(): array
    {
        return [
            [
                'key' => 'hotline',
                'label' => 'LGU hotline for SOS',
                'done' => self::isReal(Settings::string('lgu_hotline')),
                'fix' => 'Admin > Settings > LGU hotline (used by SOS)',
                'href' => route('admin.settings').'#setting-lgu_hotline',
                'action' => 'Add hotline',
            ],
            [
                'key' => 'fares',
                'label' => 'Approved fares with ordinance number',
                'done' => collect(VehicleType::cases())->every(fn ($type) => self::isReal(FareMatrix::current($type)?->ordinance_no)),
                'fix' => 'Admin > Fare Matrix: enter the approved fares and ordinance number',
                'href' => route('admin.fares'),
                'action' => 'Update fares',
            ],
            [
                'key' => 'barangays',
                'label' => 'Official barangay list',
                'done' => AuditLog::query()->where('action', 'barangays.imported')->exists(),
                'fix' => 'run php artisan mabigo:import-barangays with the LGU list',
                'href' => route('admin.settings').'#barangays',
                'action' => 'Check barangays',
            ],
            [
                'key' => 'dpo',
                'label' => 'Data Protection Officer contact',
                'done' => self::isReal(Settings::string('dpo_contact')),
                'fix' => 'Admin > Settings > Data Protection Officer',
                'href' => route('admin.settings').'#setting-dpo_contact',
                'action' => 'Add DPO',
            ],
            [
                'key' => 'legal',
                'label' => 'Privacy policy approved by the LGU',
                'done' => Settings::bool('legal_approved'),
                'fix' => 'Admin > Settings, after the DPO approves the text (RA 10173)',
                'href' => route('admin.settings').'#setting-legal_approved',
                'action' => 'Mark approved',
            ],
        ];
    }
}
