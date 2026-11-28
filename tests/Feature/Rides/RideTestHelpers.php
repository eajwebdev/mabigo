<?php

use App\Models\Driver;
use App\Models\FareMatrix;
use App\Models\Guest;
use Laravel\Sanctum\Sanctum;

const PICKUP = ['lat' => 9.7340, 'lng' => 122.9260];

function seedFares(): void
{
    FareMatrix::query()->create(['vehicle_type' => 'habal_habal', 'base_fare' => 20, 'per_km' => 10, 'minimum_fare' => 20, 'effective_from' => '2026-01-01']);
    FareMatrix::query()->create(['vehicle_type' => 'pedicab', 'base_fare' => 10, 'per_km' => 5, 'minimum_fare' => 10, 'effective_from' => '2026-01-01']);
}

function asGuest(?Guest $guest = null): Guest
{
    $guest ??= Guest::factory()->create();
    Sanctum::actingAs($guest, ['guest']);

    return $guest;
}

function asDriver(Driver $driver): Driver
{
    Sanctum::actingAs($driver->user, ['driver']);

    return $driver;
}

/** Approved, online habal-habal driver ~ $km north of the pickup. */
function onlineDriver(float $km = 0.5, string $type = 'habal_habal'): Driver
{
    $factory = Driver::factory()->approved()->online(PICKUP['lat'] + $km / 111.32, PICKUP['lng']);

    return ($type === 'pedicab' ? $factory->pedicab() : $factory->habalHabal())->create();
}

function bookingPayload(array $overrides = []): array
{
    return array_merge([
        'vehicle_type' => 'habal_habal',
        'pickup_lat' => PICKUP['lat'],
        'pickup_lng' => PICKUP['lng'],
        'pickup_address' => 'Poblacion',
        'pickup_details' => 'Near the blue gate',
        'dropoff_lat' => 9.7500,
        'dropoff_lng' => 122.9400,
        'dropoff_details' => 'School gate',
        'passenger_count' => 1,
        'note' => 'May dala ko nga bag',
    ], $overrides);
}
