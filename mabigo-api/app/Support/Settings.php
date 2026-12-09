<?php

namespace App\Support;

use App\Enums\VehicleType;
use App\Models\Setting;
use Illuminate\Contracts\Encryption\DecryptException;
use Illuminate\Support\Facades\Cache;
use Illuminate\Support\Facades\Crypt;
use InvalidArgumentException;

/**
 * LGU-editable settings: a row in `settings` overrides the default from
 * config/mabigo.php. Values are cached and typed.
 *
 *   Settings::int('max_passengers_pedicab')     // 3
 *   Settings::bool('require_passenger_otp')     // false
 *   Settings::set('search_radius_km', 4, $admin->id)
 */
class Settings
{
    private const CACHE_KEY = 'mabigo.settings';

    /**
     * setting key => [config path, type]
     *
     * @var array<string, array{0: string, 1: string}>
     */
    public const DEFINITIONS = [
        'max_passengers_habal_habal' => ['mabigo.max_passengers.habal_habal', 'int'],
        'max_passengers_pedicab' => ['mabigo.max_passengers.pedicab', 'int'],
        'search_radius_km' => ['mabigo.dispatch.search_radius_km', 'float'],
        'max_drivers_offered' => ['mabigo.dispatch.max_drivers_offered', 'int'],
        'offer_timeout_seconds' => ['mabigo.dispatch.offer_timeout_seconds', 'int'],
        'escalate_after_seconds' => ['mabigo.dispatch.escalate_after_seconds', 'int'],
        'ride_expire_minutes' => ['mabigo.dispatch.ride_expire_minutes', 'int'],
        'driver_locations_retention_days' => ['mabigo.retention_days.driver_locations', 'int'],
        'ride_locations_retention_days' => ['mabigo.retention_days.ride_locations', 'int'],
        'require_passenger_otp' => ['mabigo.require_passenger_otp', 'bool'],
        'require_lgu_permit' => ['mabigo.require_lgu_permit', 'bool'],
        'lgu_hotline' => ['mabigo.lgu_hotline', 'string'],
        'dpo_contact' => ['mabigo.dpo_contact', 'string'],
        'legal_approved' => ['mabigo.legal_approved', 'bool'],
        'eaj_facebook_url' => ['mabigo.eaj_facebook_url', 'string'],
        'emergency_number' => ['mabigo.emergency_number', 'string'],
        // Booking
        'radius_multiplier' => ['mabigo.dispatch.radius_multiplier', 'float'],
        'max_search_radius_km' => ['mabigo.dispatch.max_search_radius_km', 'float'],
        'no_show_wait_minutes' => ['mabigo.dispatch.no_show_wait_minutes', 'int'],
        'road_factor' => ['mabigo.dispatch.road_factor', 'float'],
        // Driver tracking (sent to the driver app)
        'tracking_idle_interval_seconds' => ['mabigo.tracking.idle_interval_seconds', 'int'],
        'tracking_idle_min_distance_m' => ['mabigo.tracking.idle_min_distance_m', 'int'],
        'tracking_trip_interval_seconds' => ['mabigo.tracking.trip_interval_seconds', 'int'],
        'tracking_trip_min_distance_m' => ['mabigo.tracking.trip_min_distance_m', 'int'],
        // Passenger anti-abuse
        'guest_booking_attempts' => ['mabigo.guest.booking_attempts', 'int'],
        'guest_booking_attempts_window_minutes' => ['mabigo.guest.booking_attempts_window_minutes', 'int'],
        'guest_no_show_threshold' => ['mabigo.guest.no_show_threshold', 'int'],
        'guest_no_show_window_days' => ['mabigo.guest.no_show_window_days', 'int'],
        'guest_no_show_block_days' => ['mabigo.guest.no_show_block_days', 'int'],
        // Drivers
        'license_warn_days' => ['mabigo.license.warn_days_before', 'string'],
        // SMS provider (the API key is stored encrypted with setSecret(), not here)
        'sms_provider' => ['services.sms.driver', 'string'],
        'sms_sender_name' => ['services.sms.sender_name', 'string'],
        // Service area (bounding box)
        'service_area_south' => ['mabigo.service_area.south', 'float'],
        'service_area_west' => ['mabigo.service_area.west', 'float'],
        'service_area_north' => ['mabigo.service_area.north', 'float'],
        'service_area_east' => ['mabigo.service_area.east', 'float'],
    ];

    public static function get(string $key): mixed
    {
        [$path, $type] = self::definition($key);
        $overrides = self::overrides();

        $value = array_key_exists($key, $overrides) ? $overrides[$key] : config($path);

        return self::cast($value, $type);
    }

    public static function int(string $key): int
    {
        return (int) self::get($key);
    }

    public static function float(string $key): float
    {
        return (float) self::get($key);
    }

    public static function bool(string $key): bool
    {
        return (bool) self::get($key);
    }

    public static function string(string $key): string
    {
        return (string) self::get($key);
    }

    public static function set(string $key, mixed $value, ?int $userId = null): void
    {
        [, $type] = self::definition($key);

        $stored = match ($type) {
            'bool' => self::cast($value, 'bool') ? 'true' : 'false',
            default => (string) self::cast($value, $type),
        };

        Setting::query()->updateOrCreate(['key' => $key], [
            'value' => $stored,
            'updated_by' => $userId,
            'updated_at' => now(),
        ]);

        self::flush();
    }

    /**
     * A secret (API key) saved encrypted by an admin; $fallback (from .env) when none is saved.
     * Secrets are not in DEFINITIONS, so the seeder never copies them into the database.
     */
    public static function secret(string $key, string $fallback = ''): string
    {
        $stored = self::overrides()[$key] ?? '';

        if ($stored === '') {
            return $fallback;
        }

        try {
            return Crypt::decryptString($stored);
        } catch (DecryptException) {
            return $fallback; // APP_KEY changed: ask the admin to enter the key again
        }
    }

    public static function hasSecret(string $key): bool
    {
        return (self::overrides()[$key] ?? '') !== '';
    }

    /** Save (encrypted) or, with null/'', remove an admin-entered secret. */
    public static function setSecret(string $key, ?string $value, ?int $userId = null): void
    {
        $value = trim((string) $value);

        if ($value === '') {
            Setting::query()->where('key', $key)->delete();
        } else {
            Setting::query()->updateOrCreate(['key' => $key], [
                'value' => Crypt::encryptString($value),
                'updated_by' => $userId,
                'updated_at' => now(),
            ]);
        }

        self::flush();
    }

    /** Max passengers allowed for a vehicle type. */
    public static function maxPassengers(VehicleType $type): int
    {
        return self::int('max_passengers_'.$type->value);
    }

    /** @return array{south: float, west: float, north: float, east: float} */
    public static function serviceArea(): array
    {
        return [
            'south' => self::float('service_area_south'),
            'west' => self::float('service_area_west'),
            'north' => self::float('service_area_north'),
            'east' => self::float('service_area_east'),
        ];
    }

    /** @return array{idle_interval_seconds: int, idle_min_distance_m: int, trip_interval_seconds: int, trip_min_distance_m: int} */
    public static function tracking(): array
    {
        return [
            'idle_interval_seconds' => self::int('tracking_idle_interval_seconds'),
            'idle_min_distance_m' => self::int('tracking_idle_min_distance_m'),
            'trip_interval_seconds' => self::int('tracking_trip_interval_seconds'),
            'trip_min_distance_m' => self::int('tracking_trip_min_distance_m'),
        ];
    }

    /** "30, 7" => [30, 7] (positive whole numbers, duplicates removed, largest first). */
    public static function intList(string $key): array
    {
        $days = array_map('intval', preg_split('/\s*,\s*/', trim(self::string($key)), -1, PREG_SPLIT_NO_EMPTY) ?: []);
        $days = array_values(array_unique(array_filter($days, fn (int $d) => $d > 0)));
        rsort($days);

        return $days;
    }

    /** @return array<string, mixed> all settings with their effective values */
    public static function all(): array
    {
        $out = [];
        foreach (array_keys(self::DEFINITIONS) as $key) {
            $out[$key] = self::get($key);
        }

        return $out;
    }

    /** @return array<string, string> raw default values as stored strings */
    public static function defaults(): array
    {
        $out = [];
        foreach (self::DEFINITIONS as $key => [$path, $type]) {
            $value = config($path);
            $out[$key] = $type === 'bool' ? ($value ? 'true' : 'false') : (string) $value;
        }

        return $out;
    }

    public static function flush(): void
    {
        Cache::forget(self::CACHE_KEY);
    }

    /** @return array<string, string> */
    private static function overrides(): array
    {
        return Cache::rememberForever(self::CACHE_KEY, function () {
            try {
                return Setting::query()->pluck('value', 'key')->all();
            } catch (\Throwable) {
                return []; // table not migrated yet
            }
        });
    }

    /** @return array{0: string, 1: string} */
    private static function definition(string $key): array
    {
        return self::DEFINITIONS[$key] ?? throw new InvalidArgumentException("Unknown setting [{$key}].");
    }

    private static function cast(mixed $value, string $type): mixed
    {
        return match ($type) {
            'int' => (int) $value,
            'float' => (float) $value,
            'bool' => filter_var($value, FILTER_VALIDATE_BOOLEAN),
            default => (string) $value,
        };
    }
}
