<?php

namespace App\Console\Commands;

use App\Enums\DriverStatus;
use App\Enums\RideStatus;
use App\Enums\UserRole;
use App\Enums\VehicleType;
use App\Models\Driver;
use App\Models\Guest;
use App\Models\Ride;
use App\Models\User;
use App\Support\Geo\Point;
use Illuminate\Console\Command;
use Illuminate\Support\Facades\DB;

/**
 * Prepares data for the load test in tests/load/ (Prompt 09):
 * N approved online drivers and M passengers each watching an accepted ride.
 * Writes tokens to a JSON file for k6. Use only on a staging copy.
 *
 *   php artisan mabigo:load-seed --drivers=200 --passengers=50 --out=tests/load/tokens.json
 *   php artisan mabigo:load-seed --cleanup
 */
class LoadTestSeed extends Command
{
    protected $signature = 'mabigo:load-seed
        {--drivers=200} {--passengers=50}
        {--out=tests/load/tokens.json}
        {--cleanup : Remove all load-test data}
        {--force : Allow outside APP_ENV=local (staging servers)}';

    protected $description = 'Create (or remove) load-test drivers, passengers and rides';

    private const PHONE_PREFIX = '+639880';

    public function handle(): int
    {
        if (! app()->isLocal() && ! $this->option('force')) {
            $this->error('Run this only on a local or staging copy (use --force on staging).');

            return self::FAILURE;
        }

        if ($this->option('cleanup')) {
            return $this->cleanup();
        }

        $nDrivers = (int) $this->option('drivers');
        $nPassengers = min((int) $this->option('passengers'), $nDrivers);
        $center = [9.7340, 122.9260];
        $tokens = ['drivers' => [], 'passengers' => []];

        $this->info("Creating {$nDrivers} drivers and {$nPassengers} passengers…");
        $drivers = [];

        for ($i = 0; $i < $nDrivers; $i++) {
            $phone = sprintf('%s%06d', self::PHONE_PREFIX, $i);
            $user = User::query()->firstOrCreate(['phone' => $phone], ['role' => UserRole::Driver, 'name' => "Load Driver {$i}", 'is_active' => true]);
            $lat = $center[0] + (mt_rand(-400, 400) / 10000);
            $lng = $center[1] + (mt_rand(-400, 400) / 10000);

            $driver = Driver::query()->updateOrCreate(['user_id' => $user->id], [
                'status' => DriverStatus::Approved, 'full_name' => "Load Driver {$i}", 'birthdate' => '1990-01-01',
                'vehicle_type' => $i % 3 === 0 ? VehicleType::Pedicab : VehicleType::HabalHabal,
                'plate_no' => sprintf('LT%04d', $i), 'license_no' => sprintf('LOAD-%06d', $i), 'license_expires_at' => now()->addYear()->toDateString(),
                'approved_at' => now(), 'is_online' => true, 'on_ride' => false,
                'location' => Point::make($lat, $lng), 'location_at' => now(),
            ]);
            $user->tokens()->delete();
            $drivers[] = $driver;
            $tokens['drivers'][] = ['token' => $user->createToken('load', ['driver'])->plainTextToken, 'driver_id' => $driver->id, 'lat' => $lat, 'lng' => $lng];
        }

        for ($i = 0; $i < $nPassengers; $i++) {
            $guest = Guest::query()->updateOrCreate(['device_uuid' => sprintf('10ad0000-0000-0000-0000-%012d', $i)], ['name' => "Load Passenger {$i}", 'phone' => sprintf('%s%06d', '+639881', $i)]);
            $driver = $drivers[$i];
            $ride = Ride::query()->create([
                'guest_id' => $guest->id, 'driver_id' => $driver->id, 'vehicle_type' => $driver->vehicle_type,
                'status' => RideStatus::Accepted, 'accepted_at' => now(),
                'pickup' => $driver->location, 'dropoff' => Point::make($center[0], $center[1]), 'passenger_count' => 1,
            ]);
            $driver->forceFill(['on_ride' => true])->save();
            $guest->tokens()->delete();
            $tokens['passengers'][] = ['token' => $guest->createToken('load', ['guest'])->plainTextToken, 'ride_id' => $ride->id];
        }

        $out = base_path($this->option('out'));
        @mkdir(dirname($out), 0777, true);
        file_put_contents($out, json_encode($tokens));
        $this->info("Tokens written to {$this->option('out')} (git-ignored). Remove everything afterwards with --cleanup.");

        return self::SUCCESS;
    }

    private function cleanup(): int
    {
        $userIds = User::query()->where('phone', 'like', self::PHONE_PREFIX.'%')->pluck('id');
        $driverIds = Driver::query()->whereIn('user_id', $userIds)->pluck('id');
        $guestIds = Guest::query()->where('device_uuid', 'like', '10ad0000-%')->pluck('id');

        DB::transaction(function () use ($userIds, $driverIds, $guestIds) {
            Ride::query()->whereIn('driver_id', $driverIds)->orWhereIn('guest_id', $guestIds)->delete();
            DB::table('driver_locations')->whereIn('driver_id', $driverIds)->delete();
            Driver::query()->whereIn('id', $driverIds)->delete();
            DB::table('personal_access_tokens')->where('tokenable_type', User::class)->whereIn('tokenable_id', $userIds)->delete();
            DB::table('personal_access_tokens')->where('tokenable_type', Guest::class)->whereIn('tokenable_id', $guestIds)->delete();
            User::query()->whereIn('id', $userIds)->delete();
            Guest::query()->whereIn('id', $guestIds)->delete();
        });

        @unlink(base_path($this->option('out')));
        $this->info("Removed {$driverIds->count()} drivers and {$guestIds->count()} passengers.");

        return self::SUCCESS;
    }
}
