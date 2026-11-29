<?php

namespace Database\Factories;

use App\Enums\DocumentStatus;
use App\Enums\DocumentType;
use App\Models\Driver;
use App\Models\DriverDocument;
use Illuminate\Database\Eloquent\Factories\Factory;

/**
 * @extends Factory<DriverDocument>
 */
class DriverDocumentFactory extends Factory
{
    public function definition(): array
    {
        $type = fake()->randomElement(DocumentType::cases());

        return [
            'driver_id' => Driver::factory(),
            'type' => $type,
            'path' => 'drivers/demo/'.$type->value.'.jpg',
            'status' => DocumentStatus::Pending,
        ];
    }

    public function type(DocumentType $type): static
    {
        return $this->state(fn (array $attrs) => [
            'type' => $type,
            'path' => 'drivers/'.($attrs['driver_id'] instanceof Driver ? $attrs['driver_id']->id : (is_numeric($attrs['driver_id']) ? $attrs['driver_id'] : 'demo')).'/'.$type->value.'.jpg',
        ]);
    }

    public function accepted(): static
    {
        return $this->state(['status' => DocumentStatus::Accepted, 'reviewed_at' => now()]);
    }

    public function rejected(string $reason = 'Blurry photo'): static
    {
        return $this->state(['status' => DocumentStatus::Rejected, 'reject_reason' => $reason, 'reviewed_at' => now()]);
    }
}
