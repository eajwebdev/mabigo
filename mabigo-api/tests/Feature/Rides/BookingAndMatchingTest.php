<?php

require_once __DIR__.'/RideTestHelpers.php';

use App\Enums\OfferResponse;
use App\Enums\RideStatus;
use App\Events\RideOfferClosed;
use App\Events\RideOffered;
use App\Events\RideStatusChanged;
use App\Exceptions\ApiException;
use App\Jobs\SendPush;
use App\Jobs\SendSms;
use App\Models\Driver;
use App\Models\Guest;
use App\Models\Place;
use App\Models\Ride;
use App\Models\RideOffer;
use App\Services\Rides\RideDispatcher;
use Database\Seeders\BarangaySeeder;
use Illuminate\Support\Facades\Bus;
use Illuminate\Support\Facades\Event;

beforeEach(function () {
    seedFares();
    Bus::fake([SendPush::class, SendSms::class]);
});

it('books a ride and offers it to the nearest 5 available drivers of that type', function () {
    Event::fake([RideOffered::class]);
    $near = collect([0.2, 0.4, 0.6, 0.8, 1.0, 1.2])->map(fn ($km) => onlineDriver($km));
    onlineDriver(0.1, 'pedicab');                                       // wrong type
    Driver::factory()->pending()->habalHabal()->online(PICKUP['lat'], PICKUP['lng'])->create(); // not approved
    onlineDriver(8.0);                                                  // too far
    asGuest();

    $res = $this->postJson('/api/v1/rides', bookingPayload())
        ->assertCreated()
        ->assertJsonPath('data.status', 'searching')
        ->assertJsonPath('meta.drivers_offered', 5)
        ->assertJsonPath('data.passenger_count', 1);

    $ride = Ride::query()->sole();
    expect($ride->code)->toStartWith('MBG-')
        ->and($ride->fare_estimate)->toBeGreaterThan(20)
        ->and($ride->offers()->orderBy('distance_km')->pluck('driver_id')->all())->toBe($near->take(5)->pluck('id')->all());

    Event::assertDispatchedTimes(RideOffered::class, 5);
    Event::assertDispatched(RideOffered::class, fn ($e) => $e->offer['pickup']['details'] === 'Near the blue gate' && $e->offer['timeout_seconds'] === 20);
    Bus::assertDispatched(SendPush::class, 0); // drivers in factories have no FCM token
    expect($res->json('data.share_url'))->toContain('/t/');
});

it('lets exactly one of two drivers win the same ride', function () {
    Event::fake([RideOfferClosed::class, RideStatusChanged::class, RideOffered::class]);
    [$a, $b] = [onlineDriver(0.2), onlineDriver(0.3)];
    asGuest();
    $rideId = $this->postJson('/api/v1/rides', bookingPayload())->json('data.id');

    asDriver($a);
    $this->postJson("/api/v1/rides/{$rideId}/accept")->assertOk()->assertJsonPath('data.status', 'accepted');

    asDriver($b);
    $this->postJson("/api/v1/rides/{$rideId}/accept")->assertStatus(409)->assertJsonPath('code', 'ALREADY_TAKEN');

    $ride = Ride::query()->find($rideId);
    expect($ride->driver_id)->toBe($a->id)
        ->and($a->fresh()->on_ride)->toBeTrue()
        ->and($b->fresh()->on_ride)->toBeFalse()
        ->and(RideOffer::query()->where('driver_id', $b->id)->first()->response)->toBe(OfferResponse::Taken);

    Event::assertDispatched(RideOfferClosed::class, fn ($e) => $e->driverId === $b->id && $e->reason === 'taken' && $e->broadcastAs() === 'RideTaken');
    Event::assertDispatched(RideStatusChanged::class, fn ($e) => $e->ride->status === RideStatus::Accepted);
});

it('uses one conditional UPDATE so a race cannot assign two drivers', function () {
    [$a, $b] = [onlineDriver(0.2), onlineDriver(0.3)];
    asGuest();
    $ride = Ride::query()->find($this->postJson('/api/v1/rides', bookingPayload())->json('data.id'));
    $dispatcher = app(RideDispatcher::class);

    // Simulate B's request reading the ride while A commits in between.
    $dispatcher->accept($ride, $a);
    expect(fn () => $dispatcher->accept($ride, $b))->toThrow(ApiException::class, 'Already taken');

    expect(Ride::query()->where('id', $ride->id)->where('status', 'accepted')->count())->toBe(1)
        ->and(Driver::query()->where('on_ride', true)->pluck('id')->all())->toBe([$a->id]);
});

it('refuses a driver who was not offered the ride', function () {
    onlineDriver(0.2);
    $stranger = Driver::factory()->approved()->online(9.0, 122.5)->create();
    asGuest();
    $rideId = $this->postJson('/api/v1/rides', bookingPayload())->json('data.id');

    asDriver($stranger);
    $this->postJson("/api/v1/rides/{$rideId}/accept")->assertForbidden()->assertJsonPath('code', 'NOT_OFFERED');
});

it('does not let a pending driver accept', function () {
    $pending = Driver::factory()->pending()->online()->create();
    asGuest();
    $rideId = $this->postJson('/api/v1/rides', bookingPayload())->json('data.id');

    asDriver($pending);
    $this->postJson("/api/v1/rides/{$rideId}/accept")->assertForbidden()->assertJsonPath('code', 'NOT_APPROVED');
});

it('stops a guest from booking twice', function () {
    onlineDriver(0.2);
    asGuest();
    $this->postJson('/api/v1/rides', bookingPayload())->assertCreated();

    $this->postJson('/api/v1/rides', bookingPayload())->assertStatus(409)->assertJsonPath('code', 'ACTIVE_RIDE_EXISTS');
});

it('stops a second device with the same phone from booking while one ride is active', function () {
    $first = Guest::factory()->create(['phone' => '+639171234567']);
    asGuest($first);
    $this->postJson('/api/v1/rides', bookingPayload())->assertCreated();

    asGuest(Guest::factory()->create(['phone' => '+639171234567']));
    $this->postJson('/api/v1/rides', bookingPayload())->assertStatus(409)->assertJsonPath('code', 'ACTIVE_RIDE_EXISTS');
});

it('rejects more passengers than the vehicle allows', function () {
    asGuest();

    $this->postJson('/api/v1/rides', bookingPayload(['passenger_count' => 3]))
        ->assertStatus(422)->assertJsonPath('code', 'TOO_MANY_PASSENGERS');
    $this->postJson('/api/v1/rides', bookingPayload(['vehicle_type' => 'pedicab', 'passenger_count' => 3]))
        ->assertCreated();
});

it('rejects pickups outside Mabinay', function () {
    asGuest();

    $this->postJson('/api/v1/rides', bookingPayload(['pickup_lat' => 10.3157, 'pickup_lng' => 123.8854])) // Cebu City
        ->assertStatus(422)->assertJsonPath('code', 'OUTSIDE_SERVICE_AREA');
});

it('limits booking attempts to 5 per 10 minutes per device', function () {
    asGuest();

    foreach (range(1, 5) as $i) {
        $this->postJson('/api/v1/rides', bookingPayload(['passenger_count' => 9]))->assertStatus(422);
    }

    $this->postJson('/api/v1/rides', bookingPayload())->assertStatus(429)->assertJsonPath('code', 'TOO_MANY_BOOKINGS');
});

it('accepts a place or barangay as the drop-off', function () {
    $this->seed(BarangaySeeder::class);
    $place = Place::query()->first();
    asGuest();

    $this->postJson('/api/v1/rides', collect(bookingPayload(['dropoff_place_id' => $place->id]))->except(['dropoff_lat', 'dropoff_lng'])->all())
        ->assertCreated()
        ->assertJsonPath('data.dropoff.label', $place->name)
        ->assertJsonPath('data.dropoff.lat', $place->location->lat);
});

it('expires offers after 20 s, widens the search after 30 s, and expires the ride after 3 minutes', function () {
    Event::fake([RideOffered::class, RideOfferClosed::class, RideStatusChanged::class]);
    $near = onlineDriver(1.0);
    $far = onlineDriver(4.5);              // outside 3 km, inside 6 km
    $guest = asGuest();
    $guest->update(['fcm_token' => 'guest-token']);
    $ride = Ride::query()->find($this->postJson('/api/v1/rides', bookingPayload())->json('data.id'));
    expect($ride->offers()->pluck('driver_id')->all())->toBe([$near->id]);

    $this->travel(21)->seconds();
    app(RideDispatcher::class)->tick();
    expect($ride->offers()->where('driver_id', $near->id)->first()->response)->toBe(OfferResponse::Expired);

    $this->travel(10)->seconds();          // 31 s since dispatch
    app(RideDispatcher::class)->tick();
    $ride->refresh();
    expect($ride->dispatch_round)->toBe(1)
        ->and($ride->search_radius_km)->toBe(6.0)
        ->and($ride->offers()->pluck('driver_id')->sort()->values()->all())->toBe(collect([$near->id, $far->id])->sort()->values()->all());

    $this->travel(3)->minutes();
    app(RideDispatcher::class)->tick();
    expect($ride->fresh()->status)->toBe(RideStatus::Expired);
    Bus::assertDispatched(SendPush::class, fn ($j) => $j->token === 'guest-token' && $j->data['event'] === 'RideExpired');
});

it('offers the next drivers right away when everyone declines', function () {
    $a = onlineDriver(0.5);
    asGuest();
    $rideId = $this->postJson('/api/v1/rides', bookingPayload())->json('data.id');
    $later = onlineDriver(5.0); // comes online after the first round

    asDriver($a);
    $this->postJson("/api/v1/rides/{$rideId}/decline")->assertOk();

    expect(RideOffer::query()->where('ride_id', $rideId)->where('driver_id', $later->id)->exists())->toBeTrue();
});

it('gives a driver the current offer as a fallback', function () {
    $a = onlineDriver(0.5);
    asGuest();
    $rideId = $this->postJson('/api/v1/rides', bookingPayload())->json('data.id');

    asDriver($a);
    $this->getJson('/api/v1/driver/offers/current')
        ->assertOk()
        ->assertJsonPath('data.ride_id', $rideId)
        ->assertJsonPath('data.passenger_count', 1)
        ->assertJsonPath('data.note', 'May dala ko nga bag');
});

it('estimates fares and shows nearby drivers rounded to ~100 m', function () {
    onlineDriver(0.3);
    asGuest();

    $this->getJson('/api/v1/fare/estimate?type=habal_habal&from=9.734,122.926&to=9.75,122.94')
        ->assertOk()
        ->assertJsonStructure(['distance_km', 'fare', 'fare_low', 'fare_high']);

    $res = $this->getJson('/api/v1/drivers/nearby?lat=9.734&lng=122.926&type=habal_habal')->assertOk()->assertJsonPath('count', 1);
    $lat = $res->json('drivers.0.lat');
    expect(round($lat, 3))->toBe($lat);
});
