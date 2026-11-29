<?php

namespace Database\Factories;

use App\Enums\DriverStatus;
use App\Enums\VehicleType;
use App\Models\Driver;
use App\Models\User;
use App\Support\Geo\Point;
use Illuminate\Database\Eloquent\Factories\Factory;

/**
 * A fully filled-in driver profile. Default status: pending.
 *
 * @extends Factory<Driver>
 */
class DriverFactory extends Factory
{
    /** Approximate centre of Mabinay Poblacion (placeholder). */
    public const MABINAY = [9.7340, 122.9260];

    public function definition(): array
    {
        $type = fake()->randomElement(VehicleType::cases());

        return [
            'user_id' => User::factory()->driver(),
            'status' => DriverStatus::Pending,
            'full_name' => fake()->firstName().' '.fake()->lastName(),
            'birthdate' => fake()->dateTimeBetween('-60 years', '-19 years')->format('Y-m-d'),
            'address' => 'Purok '.fake()->numberBetween(1, 8),
            'emergency_contact_name' => fake()->name(),
            'emergency_contact_phone' => '+639'.fake()->numerify('#########'),
            'vehicle_type' => $type,
            'plate_no' => $type === VehicleType::HabalHabal ? strtoupper(fake()->bothify('###??#')) : null,
            'body_no' => $type === VehicleType::Pedicab ? 'PC-'.fake()->numerify('###') : null,
            'vehicle_make' => $type === VehicleType::HabalHabal ? fake()->randomElement(['Honda TMX', 'Yamaha YTX', 'Suzuki Raider', 'Kawasaki Barako']) : 'Pedicab',
            'vehicle_color' => fake()->randomElement(['Red', 'Black', 'Blue', 'White', 'Green']),
            'license_no' => strtoupper(fake()->unique()->bothify('?##-##-######')),
            'license_expires_at' => now()->addYears(2)->toDateString(),
            'consent_tracking_at' => now(),
            'consent_privacy_at' => now(),
            'submitted_at' => now(),
            'location' => Point::zero(),
        ];
    }

    public function draft(): static
    {
        return $this->state(['status' => DriverStatus::Draft, 'submitted_at' => null]);
    }

    public function pending(): static
    {
        return $this->state(['status' => DriverStatus::Pending]);
    }

    public function approved(): static
    {
        return $this->state(['status' => DriverStatus::Approved, 'approved_at' => now()]);
    }

    public function rejected(string $reason = 'Documents do not match.'): static
    {
        return $this->state(['status' => DriverStatus::Rejected, 'status_reason' => $reason]);
    }

    public function suspended(string $reason = 'Suspended by admin.'): static
    {
        return $this->state(['status' => DriverStatus::Suspended, 'status_reason' => $reason, 'is_online' => false]);
    }

    public function habalHabal(): static
    {
        return $this->state(['vehicle_type' => VehicleType::HabalHabal, 'plate_no' => strtoupper(fake()->bothify('###??#')), 'body_no' => null]);
    }

    public function pedicab(): static
    {
        return $this->state(['vehicle_type' => VehicleType::Pedicab, 'plate_no' => null, 'body_no' => 'PC-'.fake()->numerify('###')]);
    }

    public function expiredLicense(): static
    {
        return $this->state(['license_expires_at' => now()->subDay()->toDateString()]);
    }

    /** Online at a point (default: near Mabinay Poblacion). */
    public function online(?float $lat = null, ?float $lng = null): static
    {
        return $this->state(fn () => [
            'is_online' => true,
            'location' => Point::make(
                $lat ?? self::MABINAY[0] + fake()->randomFloat(4, -0.02, 0.02),
                $lng ?? self::MABINAY[1] + fake()->randomFloat(4, -0.02, 0.02),
            ),
            'location_at' => now(),
            'location_accuracy' => 10,
        ]);
    }

    public function onRide(): static
    {
        return $this->state(['on_ride' => true]);
    }
}
