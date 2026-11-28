<?php

require_once __DIR__.'/RideTestHelpers.php';

use App\Events\DriverLocationUpdated;
use App\Models\Driver;
use App\Models\DriverLocation;
use App\Models\Ride;
use App\Models\RideLocation;
use App\Models\User;
use App\Notifications\DriverStaleNotification;
use App\Support\Geo\Point;
use Illuminate\Support\Facades\Bus;
use Illuminate\Support\Facades\DB;
use Illuminate\Support\Facades\Event;
use Illuminate\Support\Facades\Notification;

beforeEach(function () {
    seedFares();
    Bus::fake();
});

function pt(float $dLat, string $time, array $extra = []): array
{
    return array_merge(['lat' => PICKUP['lat'] + $dLat, 'lng' => PICKUP['lng'], 'accuracy' => 8, 'speed' => 5, 'bearing' => 0, 'recorded_at' => $time], $extra);
}

it('stores a batch with out-of-order and duplicate points correctly', function () {
    $driver = asDriver(onlineDriver(0.0));
    $driver->update(['location_at' => now()->subHour()]);
    $t = now()->subMinutes(2);
    $iso = fn (int $s) => $t->copy()->addSeconds($s)->format('Y-m-d\TH:i:s.vP');

    $this->postJson('/api/v1/driver/location', ['points' => [
        pt(0.0003, $iso(30)),
        pt(0.0001, $iso(10)),
        pt(0.0002, $iso(20)),
        pt(0.0002, $iso(20)),                       // duplicate in the batch
        pt(0.0004, $iso(40), ['accuracy' => 250]),  // too inaccurate
    ]])->assertOk()->assertJsonPath('stored', 3)->assertJsonPath('rejected', 1);

    // The same points again (offline queue resent) + one new.
    $this->postJson('/api/v1/driver/location', ['points' => [pt(0.0001, $iso(10)), pt(0.0005, $iso(50))]])
        ->assertOk()->assertJsonPath('stored', 1)->assertJsonPath('duplicates', 1);

    $rows = DriverLocation::query()->where('driver_id', $driver->id)->orderBy('recorded_at')->get();
    expect($rows)->toHaveCount(4)
        ->and($rows->pluck('location')->map(fn ($p) => round($p->lat - PICKUP['lat'], 4))->all())->toBe([0.0001, 0.0002, 0.0003, 0.0005])
        ->and(round($driver->fresh()->location->lat - PICKUP['lat'], 4))->toBe(0.0005);
});

it('ignores points older than 24 h and impossible jumps over 150 km/h', function () {
    $driver = asDriver(onlineDriver(0.0));

    $this->postJson('/api/v1/driver/location', ['points' => [
        pt(0.0, now()->subHours(25)->toIso8601String()),
        pt(0.0, now()->subSeconds(10)->toIso8601String()),
        pt(0.05, now()->subSeconds(5)->toIso8601String()),   // 5.5 km in 5 s
    ]])->assertOk()->assertJsonPath('stored', 1)->assertJsonPath('rejected', 2);
});

it('corrects a phone clock that is off by more than 2 minutes', function () {
    asDriver(onlineDriver(0.0));
    $deviceNow = now()->addHour(); // phone clock 1 hour ahead

    $this->postJson('/api/v1/driver/location', [
        'sent_at' => $deviceNow->toIso8601String(),
        'points' => [pt(0.0001, $deviceNow->copy()->subSeconds(5)->toIso8601String())],
    ])->assertOk()->assertJsonPath('stored', 1)->assertJsonPath('clock_adjusted', true);

    expect(DriverLocation::query()->sole()->recorded_at->diffInSeconds(now(), true))->toBeLessThan(15);
});

it('accepts epoch milliseconds from Android', function () {
    asDriver(onlineDriver(0.0));

    $this->postJson('/api/v1/driver/location', ['points' => [pt(0.0001, (string) now()->subSeconds(3)->getTimestampMs())]])
        ->assertOk()->assertJsonPath('stored', 1);
});

it('keeps the newer live position when an older offline batch arrives late', function () {
    $driver = asDriver(onlineDriver(0.0));
    $this->postJson('/api/v1/driver/location', ['points' => [pt(0.001, now()->toIso8601String())]])->assertOk();
    $this->postJson('/api/v1/driver/location', ['points' => [pt(0.0005, now()->subMinute()->toIso8601String())]])->assertOk();

    expect(round($driver->fresh()->location->lat - PICKUP['lat'], 4))->toBe(0.001);
});

it('records trip breadcrumbs and broadcasts to the ride channel during a ride', function () {
    Event::fake([DriverLocationUpdated::class]);
    $driver = onlineDriver(0.3);
    asGuest();
    $rideId = $this->postJson('/api/v1/rides', bookingPayload())->json('data.id');
    asDriver($driver);
    $this->postJson("/api/v1/rides/{$rideId}/accept")->assertOk();

    $this->postJson('/api/v1/driver/location', ['points' => [pt(0.002, now()->addSecond()->toIso8601String()), pt(0.0019, now()->addSeconds(4)->toIso8601String())]])
        ->assertOk()
        ->assertJsonPath('on_ride', true)
        ->assertJsonPath('tracking.interval_seconds', 4);

    expect(RideLocation::query()->where('ride_id', $rideId)->count())->toBe(2);
    Event::assertDispatched(DriverLocationUpdated::class, fn ($e) => $e->channel === "ride.{$rideId}");
    Event::assertDispatched(DriverLocationUpdated::class, fn ($e) => $e->channel === 'admin');
});

it('throttles admin live map broadcasts to once per 5 s per driver', function () {
    Event::fake([DriverLocationUpdated::class]);
    asDriver(onlineDriver(0.0));

    foreach (range(1, 3) as $i) {
        $this->postJson('/api/v1/driver/location', ['points' => [pt(0.0001 * $i, now()->addSeconds($i)->toIso8601String())]])->assertOk();
    }

    Event::assertDispatchedTimes(DriverLocationUpdated::class, 1);
});

it('sets drivers offline after 3 minutes without a location', function () {
    $silent = onlineDriver(0.1);
    $silent->update(['location_at' => now()->subMinutes(4)]);
    $fresh = onlineDriver(0.2);

    $this->artisan('mabigo:stale-drivers')->assertSuccessful();

    expect($silent->fresh()->is_online)->toBeFalse()->and($fresh->fresh()->is_online)->toBeTrue();
});

it('alerts admins when a driver on a ride goes silent', function () {
    Notification::fake();
    $admin = User::factory()->admin()->create();
    $driver = onlineDriver(0.1);
    $driver->update(['on_ride' => true, 'location_at' => now()->subMinutes(5)]);

    $this->artisan('mabigo:stale-drivers')->assertSuccessful();

    Notification::assertSentTo($admin, DriverStaleNotification::class);
});

it('deletes only tracking rows older than the retention period', function () {
    $driver = onlineDriver(0.1);
    $ride = Ride::factory()->completed()->forDriver($driver)->create();
    $loc = Point::make(9.734, 122.926)->toMysqlBinary();
    $row = fn ($days) => ['driver_id' => $driver->id, 'location' => $loc, 'recorded_at' => now()->subDays($days)->format('Y-m-d H:i:s.v'), 'received_at' => now()->format('Y-m-d H:i:s.v')];

    DB::table('driver_locations')->insert([$row(31), $row(29), $row(1)]);
    DB::table('ride_locations')->insert([
        ['ride_id' => $ride->id, 'driver_id' => $driver->id, 'location' => $loc, 'recorded_at' => now()->subDays(91)],
        ['ride_id' => $ride->id, 'driver_id' => $driver->id, 'location' => $loc, 'recorded_at' => now()->subDays(60)],
    ]);

    $this->artisan('mabigo:prune-locations')->assertSuccessful();

    expect(DB::table('driver_locations')->count())->toBe(2)
        ->and(DB::table('ride_locations')->count())->toBe(1);
});

it('refuses location batches from a suspended driver', function () {
    asDriver(Driver::factory()->suspended()->create());

    $this->postJson('/api/v1/driver/location', ['points' => [pt(0.0, now()->toIso8601String())]])
        ->assertForbidden()->assertJsonPath('code', 'SUSPENDED');
});
