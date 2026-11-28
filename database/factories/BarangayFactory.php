<?php

namespace Database\Factories;

use App\Models\Barangay;
use App\Support\Geo\Point;
use Illuminate\Database\Eloquent\Factories\Factory;

/**
 * @extends Factory<Barangay>
 */
class BarangayFactory extends Factory
{
    public function definition(): array
    {
        return [
            'name' => 'Brgy. '.fake()->unique()->lastName(),
            'center' => Point::make(
                fake()->randomFloat(5, 9.66, 9.80),
                fake()->randomFloat(5, 122.86, 123.02),
            ),
            'is_active' => true,
        ];
    }
}
