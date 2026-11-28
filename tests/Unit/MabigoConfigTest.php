<?php

it('has the brief defaults', function () {
    expect(config('mabigo.max_passengers'))->toBe(['habal_habal' => 2, 'pedicab' => 3])
        ->and(config('mabigo.retention_days'))->toBe(['driver_locations' => 30, 'ride_locations' => 90])
        ->and(config('mabigo.require_passenger_otp'))->toBeFalse()
        ->and(config('mabigo.require_lgu_permit'))->toBeFalse()
        ->and(config('mabigo.dispatch.max_drivers_offered'))->toBe(5)
        ->and(config('mabigo.dispatch.search_radius_km'))->toBeGreaterThan(0)
        ->and(config('mabigo.dispatch.offer_timeout_seconds'))->toBeGreaterThan(0)
        ->and(config('mabigo.guest.max_active_bookings'))->toBe(1)
        ->and(config('mabigo.guest.booking_attempts'))->toBe(5)
        ->and(config('mabigo.guest.no_show_threshold'))->toBe(3);
});

it('parses the service area bounding box', function () {
    $area = config('mabigo.service_area');

    expect($area['south'])->toBeLessThan($area['north'])
        ->and($area['west'])->toBeLessThan($area['east']);
});

it('uses Manila time and the reverb + database queue drivers', function () {
    // Tests run queues inline (phpunit.xml); the app default lives in .env.example.
    $envExample = file_get_contents(base_path('.env.example'));

    expect(config('app.timezone'))->toBe('Asia/Manila')
        ->and(config('queue.connections'))->toHaveKey('database')
        ->and(config('broadcasting.connections'))->toHaveKey('reverb')
        ->and($envExample)->toContain("QUEUE_CONNECTION=database\n")
        ->and($envExample)->toContain("BROADCAST_CONNECTION=reverb\n")
        ->and($envExample)->toContain("DB_CONNECTION=mysql\n");
});
