<?php

use App\Enums\UserRole;
use App\Enums\VehicleType;
use App\Models\Barangay;
use App\Models\Driver;
use App\Models\FareMatrix;
use App\Models\Ride;
use App\Models\Setting;
use App\Models\User;
use App\Support\Geo\Point;
use App\Support\Settings;
use Database\Seeders\BarangaySeeder;
use Database\Seeders\DatabaseSeeder;
use Database\Seeders\SuperAdminSeeder;
use Illuminate\Support\Facades\DB;

it('stores points as POINT SRID 4326 and reads them back', function () {
    $b = Barangay::factory()->create(['center' => Point::make(9.7512345, 122.9876543)]);

    $row = DB::selectOne('SELECT ST_SRID(center) srid, ST_Latitude(center) lat, ST_Longitude(center) lng FROM barangays WHERE id = ?', [$b->id]);

    expect((int) $row->srid)->toBe(4326)
        ->and((float) $row->lat)->toEqualWithDelta(9.7512345, 1e-7)
        ->and((float) $row->lng)->toEqualWithDelta(122.9876543, 1e-7)
        ->and($b->fresh()->center->lat)->toEqualWithDelta(9.7512345, 1e-7)
        ->and($b->fresh()->center->lng)->toEqualWithDelta(122.9876543, 1e-7);
});

it('accepts lat/lng arrays for point attributes', function () {
    $b = Barangay::factory()->create(['center' => ['lat' => 9.7, 'lng' => 122.9]]);

    expect($b->fresh()->center->toArray())->toBe(['lat' => 9.7, 'lng' => 122.9]);
});

it('gives a new driver a 0,0 location until the first GPS fix', function () {
    $driver = Driver::factory()->create(['location' => null]);

    expect($driver->fresh()->location->isZero())->toBeTrue();
});

it('generates a readable ride code and share token', function () {
    $ride = Ride::factory()->create();

    expect($ride->code)->toMatch('/^MBG-[2-9A-HJ-NP-Z]{5}$/')
        ->and(strlen($ride->share_token))->toBe(32);
});

it('seeds settings, barangays, places and fares (no demo data outside local)', function () {
    $this->seed(DatabaseSeeder::class);

    expect(Barangay::query()->count())->toBe(count(BarangaySeeder::NAMES))
        ->and(Setting::query()->count())->toBe(count(Settings::DEFINITIONS))
        ->and(FareMatrix::query()->count())->toBe(2)
        ->and(Driver::query()->count())->toBe(0)
        ->and(Barangay::query()->where('name', 'Poblacion')->first()->places()->count())->toBeGreaterThan(0);
});

it('creates the super admin from .env values', function () {
    config(['mabigo.admin.email' => 'lgu-admin@example.com', 'mabigo.admin.password' => 'a-long-test-password']);

    $this->seed(SuperAdminSeeder::class);

    $admin = User::query()->where('email', 'lgu-admin@example.com')->first();
    expect($admin->role)->toBe(UserRole::SuperAdmin)
        ->and(password_verify('a-long-test-password', $admin->password))->toBeTrue();
});

it('skips the super admin when ADMIN_PASSWORD is empty', function () {
    config(['mabigo.admin.email' => 'lgu-admin@example.com', 'mabigo.admin.password' => '']);

    $this->seed(SuperAdminSeeder::class);

    expect(User::query()->count())->toBe(0);
});

it('lets a settings row override the config default', function () {
    expect(Settings::int('max_passengers_pedicab'))->toBe(3)
        ->and(Settings::bool('require_passenger_otp'))->toBeFalse();

    Settings::set('max_passengers_pedicab', 4);
    Settings::set('require_passenger_otp', true);

    expect(Settings::int('max_passengers_pedicab'))->toBe(4)
        ->and(Settings::bool('require_passenger_otp'))->toBeTrue()
        ->and(Setting::query()->find('require_passenger_otp')->value)->toBe('true');
});

it('computes fares from the current fare matrix row', function () {
    FareMatrix::query()->create(['vehicle_type' => 'habal_habal', 'base_fare' => 20, 'per_km' => 10, 'minimum_fare' => 25, 'effective_from' => now()->subYear()]);
    FareMatrix::query()->create(['vehicle_type' => 'habal_habal', 'base_fare' => 30, 'per_km' => 12, 'minimum_fare' => 30, 'effective_from' => now()->addMonth()]);

    $fare = FareMatrix::current(VehicleType::HabalHabal);

    expect($fare->base_fare)->toBe(20.0)
        ->and($fare->fareFor(0.2))->toBe(25.0)   // minimum applies
        ->and($fare->fareFor(3))->toBe(50.0);
});
