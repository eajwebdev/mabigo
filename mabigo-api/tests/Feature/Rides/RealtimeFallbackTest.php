<?php

require_once __DIR__.'/RideTestHelpers.php';

use App\Events\DriverLocationUpdated;
use App\Support\Realtime;
use Illuminate\Support\Facades\Bus;
use Illuminate\Support\Facades\Event;

beforeEach(fn () => Bus::fake());

it('keeps saving locations when the WebSocket server is down, and pauses broadcasting', function () {
    Event::listen(DriverLocationUpdated::class, fn () => throw new RuntimeException('Reverb unreachable'));
    $driver = asDriver(onlineDriver(0.0));

    $this->postJson('/api/v1/driver/location', ['points' => [pt2(0.0001, now()->toIso8601String())]])
        ->assertOk()->assertJsonPath('stored', 1);

    expect(Realtime::isPaused())->toBeTrue();

    // While paused, no broadcast is attempted but data is still stored.
    $this->travel(6)->seconds();
    $this->postJson('/api/v1/driver/location', ['points' => [pt2(0.0002, now()->toIso8601String())]])
        ->assertOk()->assertJsonPath('stored', 1);

    expect($driver->fresh()->location_at)->not->toBeNull();
});

it('resumes broadcasting after the cool-down', function () {
    Realtime::send(new class {});  // succeeds (no listeners)
    expect(Realtime::isPaused())->toBeFalse();

    cache()->put('realtime:down', true, Realtime::COOL_DOWN_SECONDS);
    $this->travel(Realtime::COOL_DOWN_SECONDS + 1)->seconds();

    expect(Realtime::isPaused())->toBeFalse();
});

it('lets the passenger keep following the driver by polling while the socket is down', function () {
    Event::listen(DriverLocationUpdated::class, fn () => throw new RuntimeException('Reverb unreachable'));
    seedFares();
    $driver = onlineDriver(0.3);
    $guest = asGuest();
    $rideId = $this->postJson('/api/v1/rides', bookingPayload())->json('data.id');
    asDriver($driver);
    $this->postJson("/api/v1/rides/{$rideId}/accept")->assertOk();

    $this->postJson('/api/v1/driver/location', ['points' => [pt2(0.0025, now()->addSecond()->toIso8601String())]])->assertOk();

    asGuest($guest);
    $lat = $this->getJson("/api/v1/rides/{$rideId}")->assertOk()->json('data.driver_location.lat');
    expect(round($lat - PICKUP['lat'], 4))->toBe(0.0025);
});

function pt2(float $dLat, string $time): array
{
    return ['lat' => PICKUP['lat'] + $dLat, 'lng' => PICKUP['lng'], 'accuracy' => 8, 'speed' => 5, 'bearing' => 0, 'recorded_at' => $time];
}
