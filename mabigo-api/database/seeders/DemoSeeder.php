<?php

namespace Database\Seeders;

use App\Enums\DocumentStatus;
use App\Enums\DocumentType;
use App\Enums\DriverStatus;
use App\Enums\RideStatus;
use App\Models\Barangay;
use App\Models\Driver;
use App\Models\DriverDocument;
use App\Models\DriverStatusLog;
use App\Models\Guest;
use App\Models\Rating;
use App\Models\Ride;
use Illuminate\Database\Seeder;
use Illuminate\Support\Facades\Storage;

/**
 * Demo data for local development only: 20 drivers in mixed statuses
 * (with sample document images), 50 rides.
 */
class DemoSeeder extends Seeder
{
    public function run(): void
    {
        $barangays = Barangay::query()->pluck('id');

        $plan = [
            ['approved', 'online', 8],
            ['approved', 'offline', 3],
            ['pending', 'offline', 4],
            ['resubmit', 'offline', 1],
            ['rejected', 'offline', 1],
            ['suspended', 'offline', 1],
            ['approved_expired', 'offline', 1],
            ['draft', 'offline', 1],
        ];

        $drivers = collect();

        foreach ($plan as [$status, $online, $count]) {
            for ($i = 0; $i < $count; $i++) {
                $factory = Driver::factory()->state(['barangay_id' => $barangays->random()]);

                $factory = match ($status) {
                    'approved' => $factory->approved(),
                    'approved_expired' => $factory->approved()->expiredLicense(),
                    'pending' => $factory->pending(),
                    'resubmit' => $factory->state(['status' => DriverStatus::Resubmit, 'status_reason' => 'Please re-upload: License back (blurry)']),
                    'rejected' => $factory->rejected(),
                    'suspended' => $factory->suspended(),
                    'draft' => $factory->draft(),
                };

                if ($online === 'online') {
                    $factory = $factory->online();
                }

                $driver = $factory->create();
                $this->seedDocuments($driver, $status);

                if ($driver->status !== DriverStatus::Draft) {
                    DriverStatusLog::query()->create([
                        'driver_id' => $driver->id,
                        'from_status' => DriverStatus::Draft->value,
                        'to_status' => DriverStatus::Pending->value,
                        'reason' => 'Submitted for approval',
                    ]);
                }

                $drivers->push($driver);
            }
        }

        $approved = $drivers->filter(fn (Driver $d) => $d->status === DriverStatus::Approved);
        $guests = Guest::factory()->count(15)->create();

        for ($i = 0; $i < 50; $i++) {
            $driver = $approved->random();
            $state = fake()->randomElement(['completed', 'completed', 'completed', 'cancelled', 'expired']);
            $ride = Ride::factory()
                ->state(['guest_id' => $guests->random()->id, 'created_at' => now()->subDays(fake()->numberBetween(0, 20))->subMinutes(fake()->numberBetween(0, 600))])
                ->when($state === 'completed', fn ($f) => $f->forDriver($driver)->completed())
                ->when($state === 'cancelled', fn ($f) => $f->cancelled())
                ->when($state === 'expired', fn ($f) => $f->state(['status' => RideStatus::Expired]))
                ->create();

            if ($state === 'completed' && fake()->boolean(70)) {
                Rating::query()->create([
                    'ride_id' => $ride->id,
                    'driver_id' => $driver->id,
                    'guest_id' => $ride->guest_id,
                    'score' => fake()->numberBetween(3, 5),
                    'comment' => fake()->optional()->randomElement(['Salamat!', 'Safe driver', 'Very fast', 'Friendly']),
                ]);
            }
        }

        foreach ($approved as $driver) {
            $avg = Rating::query()->where('driver_id', $driver->id)->avg('score');
            $driver->update([
                'rating_avg' => round((float) $avg, 2),
                'rating_count' => Rating::query()->where('driver_id', $driver->id)->count(),
            ]);
        }
    }

    private function seedDocuments(Driver $driver, string $status): void
    {
        if ($status === 'draft') {
            return;
        }

        $docStatus = match ($status) {
            'approved', 'approved_expired', 'suspended' => DocumentStatus::Accepted,
            default => DocumentStatus::Pending,
        };

        foreach ($driver->requiredDocumentTypes() as $type) {
            $path = "drivers/{$driver->id}/{$type->value}.jpg";
            Storage::disk(config('mabigo.documents_disk'))->put($path, DemoImage::make($type->label(), $driver->displayName()));

            $rejected = $status === 'resubmit' && $type === DocumentType::LicenseBack;

            DriverDocument::query()->create([
                'driver_id' => $driver->id,
                'type' => $type,
                'path' => $path,
                'status' => $rejected ? DocumentStatus::Rejected : $docStatus,
                'reject_reason' => $rejected ? 'Blurry' : null,
                'reviewed_at' => $docStatus === DocumentStatus::Accepted || $rejected ? now() : null,
            ]);
        }
    }
}
