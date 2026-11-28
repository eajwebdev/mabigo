<?php

namespace Database\Factories;

use App\Models\Guest;
use Illuminate\Database\Eloquent\Factories\Factory;

/**
 * @extends Factory<Guest>
 */
class GuestFactory extends Factory
{
    public function definition(): array
    {
        return [
            'device_uuid' => fake()->unique()->uuid(),
            'name' => fake()->firstName().' '.fake()->lastName(),
            'phone' => '+639'.fake()->numerify('#########'),
            'no_show_count' => 0,
            'last_seen_at' => now(),
        ];
    }

    public function blocked(int $days = 7): static
    {
        return $this->state(['blocked_until' => now()->addDays($days)]);
    }
}
