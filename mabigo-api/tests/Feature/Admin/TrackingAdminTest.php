<?php

use App\Enums\DriverStatus;
use App\Jobs\SendSms;
use App\Models\Driver;
use App\Models\DriverLocation;
use App\Models\SosAlert;
use App\Models\User;
use App\Services\DriverHistoryService;
use App\Support\Geo\Point;
use Illuminate\Support\Facades\Bus;
use Illuminate\Support\Facades\DB;

beforeEach(fn () => $this->withoutVite());

it('simulates 10 drivers moving around Mabinay', function () {
    $this->artisan('mabigo:simulate-drivers', ['--ticks' => 3, '--interval' => 1])->assertSuccessful();

    $drivers = Driver::query()->whereHas('user', fn ($q) => $q->where('phone', 'like', '+63900000%'))->get();
    expect($drivers)->toHaveCount(10)
        ->and($drivers->every(fn ($d) => $d->is_online && $d->status === DriverStatus::Approved && ! $d->location->isZero()))->toBeTrue()
        ->and(DriverLocation::query()->count())->toBe(30);

    foreach ($drivers as $d) {
        expect($d->location->distanceTo(Point::make(9.734, 122.926)))->toBeLessThan(8000);
    }

    $this->artisan('mabigo:simulate-drivers', ['--stop' => true])->assertSuccessful();
    expect(Driver::query()->where('is_online', true)->count())->toBe(0);
});

it('lists online drivers for the live map', function () {
    Driver::factory()->approved()->online()->count(3)->create();
    Driver::factory()->approved()->create();

    $this->actingAs(User::factory()->admin()->create())
        ->getJson('/admin/data/live/drivers')
        ->assertOk()
        ->assertJsonCount(3, 'drivers')
        ->assertJsonStructure(['drivers' => [['driver_id', 'name', 'vehicle_type', 'plate', 'lat', 'lng', 'state']]]);
});

it('lists open SOS alerts for the alarm fallback (shared hosting without Reverb)', function () {
    $open = SosAlert::query()->create(['raised_by' => 'guest', 'location' => Point::make(9.73, 122.92)]);
    SosAlert::query()->create(['raised_by' => 'guest', 'location' => Point::make(9.73, 122.92), 'status' => 'handled']);

    $this->get('/admin/data/sos/open')->assertRedirect('/admin/login');

    $this->actingAs(User::factory()->admin()->create())
        ->getJson('/admin/data/sos/open')
        ->assertOk()
        ->assertJsonCount(1, 'alerts')
        ->assertJsonPath('alerts.0.sos_id', $open->id)
        ->assertJsonPath('alerts.0.raised_by', 'guest');
});

it('returns the side panel for one driver', function () {
    $driver = Driver::factory()->approved()->online()->create(['full_name' => 'Pedro Santos']);

    $this->actingAs(User::factory()->admin()->create())
        ->getJson("/admin/data/live/drivers/{$driver->id}")
        ->assertOk()
        ->assertJsonPath('driver.name', 'Pedro Santos')
        ->assertJsonPath('driver.state', 'idle');
});

it('replays a day and flags gaps longer than 2 minutes', function () {
    $driver = Driver::factory()->approved()->create();
    $t = now()->startOfDay()->addHours(8);
    $rows = [];
    foreach ([0, 15, 30, 45, 300, 315] as $sec) { // 255 s gap between 45 and 300
        $rows[] = ['driver_id' => $driver->id, 'location' => Point::make(9.734 + $sec / 100000, 122.926)->toMysqlBinary(), 'recorded_at' => $t->copy()->addSeconds($sec)->format('Y-m-d H:i:s.v'), 'received_at' => now()->format('Y-m-d H:i:s.v')];
    }
    DB::table('driver_locations')->insert($rows);

    $day = app(DriverHistoryService::class)->forDay($driver, today()->toDateString());

    expect($day['points'])->toHaveCount(6)
        ->and($day['gaps'])->toHaveCount(1)
        ->and($day['gaps'][0]['minutes'])->toBe(4.3)
        ->and($day['points'][4]['gap_before'])->toBeTrue();

    $admin = User::factory()->admin()->create();
    $this->actingAs($admin)->get('/admin/history?driver='.$driver->id.'&date='.today()->toDateString())->assertOk()->assertSee('data-history', false);

    $csv = $this->actingAs($admin)->get('/admin/history/export?driver='.$driver->id.'&date='.today()->toDateString())->assertOk()->streamedContent();
    expect(substr_count(trim($csv), "\n"))->toBe(6)->and($csv)->toContain('recorded_at,lat,lng');
});

it('warns about expiring licenses and suspends expired ones', function () {
    Bus::fake([SendSms::class]);
    $in30 = Driver::factory()->approved()->create(['license_expires_at' => today()->addDays(30)->toDateString()]);
    $in7 = Driver::factory()->approved()->create(['license_expires_at' => today()->addDays(7)->toDateString()]);
    $today = Driver::factory()->approved()->online()->create(['license_expires_at' => today()->toDateString()]);
    $fine = Driver::factory()->approved()->create(['license_expires_at' => today()->addDays(90)->toDateString()]);

    $this->artisan('mabigo:license-check')->assertSuccessful();

    Bus::assertDispatched(SendSms::class, fn ($j) => $j->phone === $in30->user->phone && str_contains($j->message, '30 days'));
    Bus::assertDispatched(SendSms::class, fn ($j) => $j->phone === $in7->user->phone && str_contains($j->message, '7 days'));
    expect($today->fresh()->status)->toBe(DriverStatus::Suspended)
        ->and($today->fresh()->is_online)->toBeFalse()
        ->and($today->fresh()->status_reason)->toContain('License expired')
        ->and($fine->fresh()->status)->toBe(DriverStatus::Approved);
});
