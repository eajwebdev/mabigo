<?php

namespace App\Support;

use App\Enums\VehicleType;
use App\Models\Setting;
use Illuminate\Support\Facades\Cache;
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

    /** Max passengers allowed for a vehicle type. */
    public static function maxPassengers(VehicleType $type): int
    {
        return self::int('max_passengers_'.$type->value);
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
