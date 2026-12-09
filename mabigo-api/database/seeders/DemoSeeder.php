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
use App\Services\Rides\FareCalculator;
use App\Support\Geo\Point;
use Illuminate\Database\Seeder;
use Illuminate\Support\Carbon;
use Illuminate\Support\Collection;
use Illuminate\Support\Facades\Storage;

/**
 * Demo data for local development and presentations only (never production):
 * 20 drivers in mixed statuses (with sample document images), 25 passengers and
 * about 120 rides over the last 14 days, all between real Mabinay barangays.
 * Every name is a made-up combination of common Visayan first names and surnames.
 */
class DemoSeeder extends Seeder
{
    private const FIRST_NAMES = [
        'Rodel', 'Jessa Mae', 'Arnel', 'Rowena', 'Junrey', 'Kristine', 'Ramil', 'Maricel', 'Jomar', 'Lovely',
        'Dodong', 'Analyn', 'Ricky', 'Cherry Mae', 'Nestor', 'Glydel', 'Ronald', 'Jocelyn', 'Reymark', 'Mylene',
        'Edgar', 'Shiela', 'Alvin', 'Daisy', 'Ruel', 'Marites', 'Jerome', 'Grace', 'Noel', 'April Joy',
        'Randy', 'Liezel', 'Rommel', 'Joan', 'Elmer', 'Rhea', 'Jun', 'Annabel', 'Marlon', 'Ivy',
    ];

    private const SURNAMES = [
        'Abellana', 'Villaflor', 'Cadiz', 'Tumulak', 'Ybanez', 'Canete', 'Alcoseba', 'Sumalinog', 'Paquibot',
        'Baguio', 'Rosales', 'Lapiz', 'Cabahug', 'Dumaguit', 'Gimena', 'Remolador', 'Bacalso', 'Sarmiento',
        'Montebon', 'Pino', 'Enriquez', 'Labrador', 'Quiamco', 'Sanchez', 'Tabanao', 'Ompad', 'Gabutan',
        'Navarro', 'Ruiz', 'Catubig',
    ];

    private const COMMENTS = [
        'Salamat kaayo!', 'Luwas ug paspas.', 'Amping kanunay, kuya!', 'Friendly kaayo ang driver.',
        'Safe driver', 'On time sa pickup.', 'Limpyo ang pedicab.', null, null,
    ];

    private const PICKUP_DETAILS = [
        'Tapad sa tindahan', 'Atubangan sa kapilya', 'Blue gate', 'Basketball court', 'Waiting shed',
        'Sa may school gate', 'Near the health center', null,
    ];

    /** @var array<string, true> */
    private array $usedNames = [];

    public function run(): void
    {
        $barangays = Barangay::query()->where('is_active', true)->get();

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
                $factory = Driver::factory()->state([
                    'barangay_id' => $barangays->random()->id,
                    'full_name' => $this->name(),
                    'emergency_contact_name' => $this->name(),
                ]);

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
        $guests = collect(range(1, 25))->map(fn () => Guest::factory()->create(['name' => $this->name()]));

        $this->seedRides($approved, $guests, $barangays);

        foreach ($approved as $driver) {
            $avg = Rating::query()->where('driver_id', $driver->id)->avg('score');
            $driver->update([
                'rating_avg' => round((float) $avg, 2),
                'rating_count' => Rating::query()->where('driver_id', $driver->id)->count(),
            ]);
        }
    }

    /**
     * About 120 finished rides over the last 14 days, a few more each week (so the
     * dashboard chart climbs), between real barangays 1.5 to 9 km apart.
     *
     * @param  Collection<int, Driver>  $approved
     * @param  Collection<int, Guest>  $guests
     * @param  Collection<int, Barangay>  $barangays
     */
    private function seedRides(Collection $approved, Collection $guests, Collection $barangays): void
    {
        $fares = app(FareCalculator::class);

        for ($daysAgo = 13; $daysAgo >= 0; $daysAgo--) {
            $count = $daysAgo === 0 ? 7 : fake()->numberBetween(5, 7) + intdiv(13 - $daysAgo, 3);

            for ($n = 0; $n < $count; $n++) {
                $driver = $approved->random();
                [$from, $fromName, $to, $toBarangay] = $this->trip($barangays);
                $estimate = $fares->estimate($driver->vehicle_type, $from, $to);

                // Rides happen 6:00 to 19:00; today's stop before the current time.
                $created = today()->subDays($daysAgo)->setTime(fake()->numberBetween(6, 18), fake()->numberBetween(0, 59));
                if ($created->isFuture()) {
                    $created = now()->subMinutes(fake()->numberBetween(20, 300));
                }

                $state = fake()->randomElement(['completed', 'completed', 'completed', 'completed', 'completed', 'cancelled', 'expired']);
                $max = $driver->vehicle_type->value === 'pedicab' ? 3 : 2;

                $ride = Ride::factory()->create([
                    'guest_id' => $guests->random()->id,
                    'vehicle_type' => $driver->vehicle_type,
                    'pickup' => $from,
                    'pickup_address' => $fromName,
                    'pickup_details' => fake()->randomElement(self::PICKUP_DETAILS),
                    'dropoff' => $to,
                    'dropoff_barangay_id' => $toBarangay->id,
                    'dropoff_details' => null,
                    'passenger_count' => fake()->boolean(75) ? 1 : fake()->numberBetween(2, $max),
                    'est_distance_km' => $estimate['distance_km'],
                    'fare_estimate' => $estimate['fare'],
                    ...$this->lifecycle($state, $driver, $created),
                ]);

                if ($state === 'completed' && fake()->boolean(75)) {
                    Rating::query()->forceCreate([
                        'ride_id' => $ride->id,
                        'driver_id' => $driver->id,
                        'guest_id' => $ride->guest_id,
                        'score' => fake()->randomElement([5, 5, 5, 5, 4, 4, 3]),
                        'comment' => fake()->randomElement(self::COMMENTS),
                        'created_at' => $ride->completed_at,
                    ]);
                }
            }
        }
    }

    /**
     * Status and timestamps that agree with the ride's own creation time.
     *
     * @return array<string, mixed>
     */
    private function lifecycle(string $state, Driver $driver, Carbon $created): array
    {
        $at = fn (int $minutes) => $created->copy()->addMinutes($minutes)->addSeconds(fake()->numberBetween(0, 50));

        return match ($state) {
            'completed' => [
                'status' => RideStatus::Completed,
                'driver_id' => $driver->id,
                'accepted_at' => $at(0),
                'arrived_at' => $at(fake()->numberBetween(3, 8)),
                'started_at' => $at(9),
                'completed_at' => $at(fake()->numberBetween(18, 32)),
                'created_at' => $created,
                'updated_at' => $at(33),
            ],
            'cancelled' => [
                'status' => RideStatus::Cancelled,
                'cancelled_at' => $at(1),
                'cancelled_by' => 'guest',
                'cancel_reason' => fake()->randomElement(['Changed my mind', 'Got a ride already', 'Wrong pickup point']),
                'created_at' => $created,
                'updated_at' => $at(1),
            ],
            'expired' => [
                'status' => RideStatus::Expired,
                'cancelled_at' => $at(3),
                'cancelled_by' => 'system',
                'cancel_reason' => 'No driver accepted in time',
                'created_at' => $created,
                'updated_at' => $at(3),
            ],
        };
    }

    /**
     * A pickup near one barangay centre and a drop-off at another, 1.5 to 9 km of road apart.
     *
     * @param  Collection<int, Barangay>  $barangays
     * @return array{0: Point, 1: string, 2: Point, 3: Barangay}
     */
    private function trip(Collection $barangays): array
    {
        $fares = app(FareCalculator::class);
        $poblacion = $barangays->firstWhere('name', 'Poblacion') ?? $barangays->first();

        for ($try = 0; $try < 40; $try++) {
            // Most trips start in or near the Poblacion.
            $origin = fake()->boolean(55) ? $poblacion : $barangays->random();
            $dest = $barangays->where('id', '!=', $origin->id)->random();

            $from = Point::make(
                $origin->center->lat + fake()->randomFloat(4, -0.004, 0.004),
                $origin->center->lng + fake()->randomFloat(4, -0.004, 0.004),
            );
            $km = $fares->roadKm($from, $dest->center);

            if ($km >= 1.5 && $km <= 9) {
                return [$from, 'Purok '.fake()->numberBetween(1, 7).', '.$origin->name.', Mabinay', $dest->center, $dest];
            }
        }

        return [$poblacion->center, 'Poblacion, Mabinay', $dest->center, $dest];
    }

    /** A unique made-up name such as "Rodel Abellana". */
    private function name(): string
    {
        do {
            $name = fake()->randomElement(self::FIRST_NAMES).' '.fake()->randomElement(self::SURNAMES);
        } while (isset($this->usedNames[$name]));

        $this->usedNames[$name] = true;

        return $name;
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
