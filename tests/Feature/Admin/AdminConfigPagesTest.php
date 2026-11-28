<?php

use App\Livewire\Admin\Admins;
use App\Livewire\Admin\FareMatrixPage;
use App\Livewire\Admin\ReportsAndBlocks;
use App\Livewire\Admin\SettingsPage;
use App\Livewire\Admin\SosAlerts;
use App\Models\AuditLog;
use App\Models\Barangay;
use App\Models\BlockedContact;
use App\Models\FareMatrix;
use App\Models\Place;
use App\Models\SosAlert;
use App\Models\User;
use App\Support\Geo\Point;
use App\Support\Settings;
use Livewire\Livewire;

beforeEach(function () {
    $this->withoutVite();
    $this->admin = User::factory()->superAdmin()->create();
    $this->actingAs($this->admin);
});

it('saves settings and records the change', function () {
    Livewire::test(SettingsPage::class)
        ->set('values.max_passengers_pedicab', 4)
        ->set('values.require_lgu_permit', true)
        ->call('saveSettings')
        ->assertHasNoErrors();

    expect(Settings::int('max_passengers_pedicab'))->toBe(4)
        ->and(Settings::bool('require_lgu_permit'))->toBeTrue()
        ->and(AuditLog::query()->where('action', 'settings.updated')->sole()->changes)->toHaveKeys(['max_passengers_pedicab', 'require_lgu_permit']);
});

it('adds a barangay and a place with a map pin', function () {
    Livewire::test(SettingsPage::class)
        ->call('editBarangay')->set('editName', 'Test Barangay')->set('lat', 9.75)->set('lng', 122.95)->call('saveLocation')->assertHasNoErrors();

    $b = Barangay::query()->where('name', 'Test Barangay')->sole();
    expect($b->center->lat)->toBe(9.75);

    Livewire::test(SettingsPage::class)
        ->call('editPlace')->set('editName', 'Chapel')->set('editBarangayId', $b->id)->set('lat', 9.751)->set('lng', 122.951)->call('saveLocation')->assertHasNoErrors();
    expect(Place::query()->where('name', 'Chapel')->sole()->barangay_id)->toBe($b->id);
});

it('adds and edits fare rows', function () {
    Livewire::test(FareMatrixPage::class)
        ->set('vehicle_type', 'pedicab')->set('base_fare', '12')->set('per_km', '6')->set('minimum_fare', '12')
        ->set('effective_from', today()->toDateString())->set('ordinance_no', 'MO-2026-01')
        ->call('save')->assertHasNoErrors();

    $row = FareMatrix::query()->sole();
    Livewire::test(FareMatrixPage::class)->call('edit', $row->id)->set('per_km', '7')->call('save');
    expect($row->fresh()->per_km)->toBe(7.0);
});

it('blocks a phone so the guest session is refused', function () {
    Livewire::test(ReportsAndBlocks::class)
        ->set('blockType', 'phone')->set('blockValue', '0917 123 4567')->set('blockReason', 'Prank bookings')
        ->call('block')->assertHasNoErrors();

    expect(BlockedContact::query()->sole()->value)->toBe('+639171234567');

    $this->postJson('/api/v1/guest/session', ['device_uuid' => fake()->uuid(), 'name' => 'Prankster', 'phone' => '09171234567'])
        ->assertForbidden()->assertJsonPath('code', 'BLOCKED');
});

it('marks an SOS handled with a required note', function () {
    $sos = SosAlert::query()->create(['raised_by' => 'guest', 'location' => Point::make(9.73, 122.92)]);

    Livewire::test(SosAlerts::class)->call('startHandling', $sos->id)->set('note', '')->call('markHandled')->assertHasErrors('note');
    Livewire::test(SosAlerts::class)->call('startHandling', $sos->id)->set('note', 'Called the passenger, all safe')->call('markHandled')->assertHasNoErrors();

    expect($sos->fresh()->status->value)->toBe('handled')
        ->and($sos->fresh()->handled_by)->toBe($this->admin->id);
});

it('lets a super admin create and deactivate admins but not themselves', function () {
    Livewire::test(Admins::class)
        ->set('name', 'Maria Staff')->set('email', 'maria@mabinay.gov.ph')->set('role', 'admin')->set('password', 'a-strong-pass-123')
        ->call('create')->assertHasNoErrors();

    $maria = User::query()->where('email', 'maria@mabinay.gov.ph')->sole();
    Livewire::test(Admins::class)->call('toggleActive', $maria->id);
    expect($maria->fresh()->is_active)->toBeFalse();

    Livewire::test(Admins::class)->call('toggleActive', $this->admin->id)->assertHasErrors('action');
});
