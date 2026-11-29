<?php

require_once __DIR__.'/RideTestHelpers.php';

use App\Enums\RideStatus;
use App\Events\SosRaised;
use App\Jobs\SendPush;
use App\Jobs\SendSms;
use App\Models\BlockedContact;
use App\Models\Driver;
use App\Models\Guest;
use App\Models\Ride;
use App\Models\SosAlert;
use App\Support\Settings;
use Illuminate\Support\Facades\Bus;
use Illuminate\Support\Facades\Event;

beforeEach(function () {
    seedFares();
    Bus::fake([SendPush::class, SendSms::class]);
});

function acceptedRide(?Guest $guest = null, ?Driver $driver = null): array
{
    $driver ??= onlineDriver(0.3);
    $guest = asGuest($guest);
    $ride = Ride::query()->find(test()->postJson('/api/v1/rides', bookingPayload())->json('data.id'));
    asDriver($driver);
    test()->postJson("/api/v1/rides/{$ride->id}/accept")->assertOk();

    return [$ride->fresh(), $guest, $driver];
}

it('runs a full trip: accepted, arrived, on trip, completed', function () {
    [$ride, $guest, $driver] = acceptedRide();

    $this->postJson("/api/v1/rides/{$ride->id}/arrived")->assertOk()->assertJsonPath('data.status', 'arrived');
    $this->postJson("/api/v1/rides/{$ride->id}/start")->assertOk()->assertJsonPath('data.status', 'on_trip')
        ->assertJsonPath('data.passenger.name', $guest->name);
    $this->postJson("/api/v1/rides/{$ride->id}/complete")->assertOk()->assertJsonPath('data.status', 'completed');

    $ride->refresh();
    expect($ride->arrived_at)->not->toBeNull()
        ->and($ride->started_at)->not->toBeNull()
        ->and($ride->completed_at)->not->toBeNull()
        ->and($driver->fresh()->on_ride)->toBeFalse();
});

it('shows the passenger the driver card, live position and ETA', function () {
    [$ride, $guest, $driver] = acceptedRide();

    asGuest($guest);
    $this->getJson("/api/v1/rides/{$ride->id}")
        ->assertOk()
        ->assertJsonPath('data.driver.name', $driver->displayName())
        ->assertJsonPath('data.driver.lgu_verified', true)
        ->assertJsonPath('data.driver.plate', $driver->plate_no)
        ->assertJsonStructure(['data' => ['driver_location' => ['lat', 'lng', 'recorded_at', 'age_seconds'], 'eta_minutes']]);
    $this->getJson('/api/v1/rides/active')->assertOk()->assertJsonPath('data.id', $ride->id);
});

it('rejects invalid transitions', function () {
    [$ride] = acceptedRide();

    $this->postJson("/api/v1/rides/{$ride->id}/complete")->assertStatus(422)->assertJsonPath('code', 'INVALID_TRANSITION');
    $this->postJson("/api/v1/rides/{$ride->id}/start")->assertStatus(422)->assertJsonPath('code', 'INVALID_TRANSITION');
});

it('keeps other people out of a ride', function () {
    [$ride] = acceptedRide();

    asGuest(); // a different guest
    $this->getJson("/api/v1/rides/{$ride->id}")->assertForbidden()->assertJsonPath('code', 'NOT_RIDE_PARTY');
    asDriver(onlineDriver(0.4));
    $this->postJson("/api/v1/rides/{$ride->id}/arrived")->assertForbidden()->assertJsonPath('code', 'NOT_RIDE_PARTY');
});

it('lets the guest cancel and frees the driver', function () {
    [$ride, $guest, $driver] = acceptedRide();
    $driver->user->update(['fcm_token' => 'driver-token']);

    asGuest($guest);
    $this->postJson("/api/v1/rides/{$ride->id}/cancel", ['reason' => 'Nakasakay na ko'])->assertOk()->assertJsonPath('data.status', 'cancelled');

    expect($driver->fresh()->on_ride)->toBeFalse()
        ->and($ride->fresh()->cancelled_by->value)->toBe('guest');
    Bus::assertDispatched(SendPush::class, fn ($j) => $j->token === 'driver-token' && $j->data['event'] === 'RideCancelled');
});

it('only allows a no-show 5 minutes after arriving, then blocks after 3 no-shows in 30 days', function () {
    $guest = Guest::factory()->create();

    foreach (range(1, 3) as $i) {
        [$ride, , $driver] = acceptedRide($guest);
        $this->postJson("/api/v1/rides/{$ride->id}/arrived")->assertOk();

        if ($i === 1) {
            $this->postJson("/api/v1/rides/{$ride->id}/no-show")->assertStatus(422)->assertJsonPath('code', 'NO_SHOW_TOO_EARLY');
        }

        $this->travel(6)->minutes();
        $this->postJson("/api/v1/rides/{$ride->id}/report", ['type' => 'no_show'])->assertCreated();
        expect($ride->fresh()->status)->toBe(RideStatus::NoShow);
    }

    $guest->refresh();
    expect($guest->no_show_count)->toBe(3)
        ->and($guest->blocked_until->isFuture())->toBeTrue()
        ->and(BlockedContact::query()->where('value', $guest->phone)->exists())->toBeTrue()
        ->and(BlockedContact::query()->where('value', $guest->device_uuid)->exists())->toBeTrue();

    $this->postJson('/api/v1/guest/session', ['device_uuid' => $guest->device_uuid, 'name' => $guest->name, 'phone' => $guest->phone])
        ->assertForbidden()->assertJsonPath('code', 'BLOCKED');

    $this->travel(8)->days();
    $this->postJson('/api/v1/guest/session', ['device_uuid' => $guest->device_uuid, 'name' => $guest->name, 'phone' => $guest->phone])->assertOk();
});

it('lets the passenger rate once after completion and updates the driver average', function () {
    [$ride, $guest, $driver] = acceptedRide();
    asGuest($guest);
    $this->postJson("/api/v1/rides/{$ride->id}/rate", ['score' => 5])->assertStatus(422)->assertJsonPath('code', 'NOT_COMPLETED');

    asDriver($driver);
    foreach (['arrived', 'start', 'complete'] as $step) {
        $this->postJson("/api/v1/rides/{$ride->id}/{$step}")->assertOk();
    }

    asGuest($guest);
    $this->postJson("/api/v1/rides/{$ride->id}/rate", ['score' => 4, 'comment' => 'Salamat!'])->assertCreated();
    $this->postJson("/api/v1/rides/{$ride->id}/rate", ['score' => 5])->assertStatus(409)->assertJsonPath('code', 'ALREADY_RATED');

    expect($driver->fresh()->rating_avg)->toBe(4.0)->and($driver->fresh()->rating_count)->toBe(1);
});

it('raises an SOS to the admin panel and texts the LGU hotline', function () {
    Event::fake([SosRaised::class]);
    Settings::set('lgu_hotline', '09171112222');
    [$ride, $guest] = acceptedRide();

    asGuest($guest);
    $this->postJson("/api/v1/rides/{$ride->id}/sos", ['lat' => 9.735, 'lng' => 122.927])
        ->assertCreated()
        ->assertJsonPath('lgu_hotline', '09171112222')
        ->assertJsonPath('emergency_number', '911');

    expect(SosAlert::query()->sole()->raised_by->value)->toBe('guest');
    Event::assertDispatched(SosRaised::class);
    Bus::assertDispatched(SendSms::class, fn ($j) => $j->phone === '09171112222' && str_contains($j->message, $ride->code) && str_contains($j->message, 'maps.google.com'));
});

it('texts the driver emergency contact when the driver raises SOS', function () {
    [$ride, , $driver] = acceptedRide();

    $this->postJson("/api/v1/rides/{$ride->id}/sos", ['lat' => 9.735, 'lng' => 122.927])->assertCreated();

    Bus::assertDispatched(SendSms::class, fn ($j) => $j->phone === $driver->emergency_contact_phone);
});

it('authorizes ride channels only for the ride parties', function () {
    config(['broadcasting.default' => 'reverb', 'broadcasting.connections.reverb.key' => 'k', 'broadcasting.connections.reverb.secret' => 's', 'broadcasting.connections.reverb.app_id' => '1']);
    require base_path('routes/channels.php'); // register the channels on the reverb broadcaster
    [$ride, $guest, $driver] = acceptedRide();
    $auth = fn () => $this->postJson('/api/v1/broadcasting/auth', ['socket_id' => '1234.5678', 'channel_name' => "private-ride.{$ride->id}"]);

    asGuest($guest);
    $auth()->assertOk()->assertJsonStructure(['auth']);
    asDriver($driver);
    $auth()->assertOk();
    asGuest();
    $auth()->assertForbidden();
    asDriver($driver);
    $this->postJson('/api/v1/broadcasting/auth', ['socket_id' => '1234.5678', 'channel_name' => 'private-driver.'.$driver->id])->assertOk();
    $this->postJson('/api/v1/broadcasting/auth', ['socket_id' => '1234.5678', 'channel_name' => 'private-admin'])->assertForbidden();
});

it('shares the trip with family until it ends', function () {
    $this->withoutVite();
    [$ride, , $driver] = acceptedRide();

    $this->get('/t/'.$ride->share_token)->assertOk()->assertSee($driver->plate_no)->assertSee('LGU Verified')
        ->assertSee('href="https://www.facebook.com/eajwebdev"', false);
    $this->getJson('/t/'.$ride->share_token.'/status')->assertOk()->assertJsonPath('ended', false)
        ->assertJsonStructure(['driver_location' => ['lat', 'lng']])->assertJsonMissingPath('driver.phone');

    foreach (['arrived', 'start', 'complete'] as $step) {
        $this->postJson("/api/v1/rides/{$ride->id}/{$step}")->assertOk();
    }

    $this->getJson('/t/'.$ride->share_token.'/status')->assertOk()->assertJsonPath('ended', true)->assertJsonPath('driver_location', null);
    $this->get('/t/not-a-real-token')->assertNotFound();
});
