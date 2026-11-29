<?php

use App\Jobs\QueueHeartbeat;
use App\Support\Heartbeat;

it('reports failing deep health when the scheduler or queue has stopped', function () {
    $this->getJson('/api/v1/health/deep')->assertStatus(503)
        ->assertJsonPath('status', 'failing')
        ->assertJsonPath('checks.database', true)
        ->assertJsonPath('checks.scheduler', false)
        ->assertJsonPath('checks.queue', false);
});

it('reports healthy while both heartbeats are fresh and failing when they go stale', function () {
    Heartbeat::beat('scheduler');
    QueueHeartbeat::dispatch(); // sync queue in tests
    $this->getJson('/api/v1/health/deep')->assertOk()->assertJsonPath('status', 'ok');

    $this->travel(Heartbeat::STALE_SECONDS + 5)->seconds();
    $this->getJson('/api/v1/health/deep')->assertStatus(503);
});

it('keeps the simple health check independent of background services', function () {
    $this->getJson('/api/v1/health')->assertOk()->assertJsonPath('status', 'ok');
});

it('refuses to call an unconfigured server ready', function () {
    $this->artisan('mabigo:preflight')
        ->expectsOutputToContain('NOT READY')
        ->assertFailed();
});
