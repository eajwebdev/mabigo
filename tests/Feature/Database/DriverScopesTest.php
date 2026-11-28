<?php

use App\Enums\VehicleType;
use App\Models\Driver;
use Illuminate\Support\Facades\DB;

const POB_LAT = 9.7340;
const POB_LNG = 122.9260;

it('returns nearest drivers ordered by distance within the radius', function () {
    // ~0.11 km, ~1.1 km, ~2.2 km north of the pickup, and one ~5.5 km away.
    $far = Driver::factory()->approved()->habalHabal()->online(POB_LAT + 0.050, POB_LNG)->create();
    $mid = Driver::factory()->approved()->habalHabal()->online(POB_LAT + 0.010, POB_LNG)->create();
    $near = Driver::factory()->approved()->habalHabal()->online(POB_LAT + 0.001, POB_LNG)->create();
    $next = Driver::factory()->approved()->habalHabal()->online(POB_LAT + 0.020, POB_LNG)->create();

    $result = Driver::query()->available(VehicleType::HabalHabal)->nearest(POB_LAT, POB_LNG, 3)->get();

    expect($result->pluck('id')->all())->toBe([$near->id, $mid->id, $next->id])
        ->and($result->pluck('id'))->not->toContain($far->id)
        ->and($result->first()->distance_m)->toBeGreaterThan(100)->toBeLessThan(125);
});

it('excludes pending, suspended, expired-license, offline, busy and wrong-type drivers', function () {
    $ok = Driver::factory()->approved()->habalHabal()->online()->create();

    Driver::factory()->pending()->habalHabal()->online()->create();
    Driver::factory()->suspended()->habalHabal()->online()->create();
    Driver::factory()->rejected()->habalHabal()->online()->create();
    Driver::factory()->approved()->habalHabal()->online()->expiredLicense()->create();
    Driver::factory()->approved()->habalHabal()->create();               // offline
    Driver::factory()->approved()->habalHabal()->online()->onRide()->create();
    Driver::factory()->approved()->pedicab()->online()->create();        // other type

    expect(Driver::query()->available(VehicleType::HabalHabal)->pluck('id')->all())->toBe([$ok->id]);
});

it('treats a license expiring today as still valid', function () {
    $today = Driver::factory()->approved()->online()->create(['license_expires_at' => today()->toDateString()]);

    expect(Driver::query()->available()->pluck('id'))->toContain($today->id);
});

it('ignores drivers without a GPS fix (POINT 0 0)', function () {
    Driver::factory()->approved()->create(['is_online' => true]); // location stays 0,0

    expect(Driver::query()->available()->nearest(POB_LAT, POB_LNG, 50)->count())->toBe(0);
});

it('lets the nearest query use the spatial index', function () {
    $q = Driver::query()->available(VehicleType::HabalHabal)->nearest(POB_LAT, POB_LNG, 3);
    $plan = DB::select('EXPLAIN '.$q->toSql(), $q->getBindings())[0];

    expect($plan->possible_keys)->toContain('drivers_location_spatialindex');
});
