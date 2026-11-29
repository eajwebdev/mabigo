<?php

namespace Database\Factories;

use App\Enums\RideStatus;
use App\Enums\VehicleType;
use App\Models\Driver;
use App\Models\Guest;
use App\Models\Ride;
use App\Support\Geo\Point;
use Illuminate\Database\Eloquent\Factories\Factory;

/**
 * @extends Factory<Ride>
 */
class RideFactory extends Factory
{
    public function definition(): array
    {
        [$lat, $lng] = DriverFactory::MABINAY;
        $pickup = Point::make($lat + fake()->randomFloat(4, -0.03, 0.03), $lng + fake()->randomFloat(4, -0.03, 0.03));
        $dropoff = Point::make($lat + fake()->randomFloat(4, -0.05, 0.05), $lng + fake()->randomFloat(4, -0.05, 0.05));
        $km = round($pickup->distanceTo($dropoff) / 1000 * 1.4, 2);

        return [
            'guest_id' => Guest::factory(),
            'driver_id' => null,
            'vehicle_type' => fake()->randomElement(VehicleType::cases()),
            'status' => RideStatus::Searching,
            'pickup' => $pickup,
            'pickup_address' => 'Near '.fake()->streetName(),
            'pickup_details' => fake()->randomElement(['Tapad sa tindahan', 'Near the chapel', 'Blue gate', 'Basketball court']),
            'dropoff' => $dropoff,
            'dropoff_details' => fake()->optional()->randomElement(['Municipal Hall', 'Public Market', 'School gate']),
            'passenger_count' => 1,
            'est_distance_km' => $km,
            'fare_estimate' => round(max(20, 20 + 10 * $km), 2),
            'search_radius_km' => 3,
        ];
    }

    public function forDriver(Driver $driver): static
    {
        return $this->state(['driver_id' => $driver->id, 'vehicle_type' => $driver->vehicle_type]);
    }

    public function accepted(): static
    {
        return $this->state(fn (array $a) => [
            'status' => RideStatus::Accepted,
            'driver_id' => $a['driver_id'] ?? Driver::factory()->approved()->online(),
            'accepted_at' => now(),
        ]);
    }

    public function completed(): static
    {
        return $this->state(fn (array $a) => [
            'status' => RideStatus::Completed,
            'driver_id' => $a['driver_id'] ?? Driver::factory()->approved(),
            'accepted_at' => now()->subMinutes(25),
            'arrived_at' => now()->subMinutes(20),
            'started_at' => now()->subMinutes(18),
            'completed_at' => now()->subMinutes(5),
        ]);
    }

    public function cancelled(): static
    {
        return $this->state([
            'status' => RideStatus::Cancelled,
            'cancelled_at' => now(),
            'cancelled_by' => 'guest',
            'cancel_reason' => 'Changed my mind',
        ]);
    }
}
