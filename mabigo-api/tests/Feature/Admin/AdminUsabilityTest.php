<?php

use App\Enums\DocumentType;
use App\Livewire\Admin\Approvals\Review;
use App\Livewire\Admin\Dashboard;
use App\Livewire\Admin\SettingsPage;
use App\Models\User;
use App\Support\LguSetup;
use App\Support\Settings;
use Livewire\Livewire;

beforeEach(function () {
    $this->withoutVite();
    $this->actingAs(User::factory()->superAdmin()->create());
});

it('shows the go-live checklist until the LGU data is entered', function () {
    Settings::set('lgu_hotline', 'TODO');

    Livewire::test(Dashboard::class)
        ->assertSee('Finish setup before going live')
        ->assertSee('LGU hotline for SOS')
        ->assertSee('Add hotline');

    expect(collect(LguSetup::items())->firstWhere('key', 'hotline')['done'])->toBeFalse();

    Settings::set('lgu_hotline', '0917 123 4567');
    expect(collect(LguSetup::items())->firstWhere('key', 'hotline')['done'])->toBeTrue();
});

it('shows an unset contact as empty and keeps it unset when saved blank', function () {
    Settings::set('lgu_hotline', 'TODO');

    Livewire::test(SettingsPage::class)
        ->assertSet('values.lgu_hotline', '')
        ->assertSee('Not set yet')
        ->call('saveSettings')
        ->assertHasNoErrors();

    expect(Settings::string('lgu_hotline'))->toBe('TODO');
});

it('groups every editable setting exactly once', function () {
    $grouped = collect(SettingsPage::GROUPS)->flatMap(fn ($fields) => array_keys($fields))->all();

    expect($grouped)->toHaveCount(count(SettingsPage::EDITABLE))
        ->and(array_diff(array_keys(SettingsPage::EDITABLE), $grouped))->toBe([]);
});

it('offers reject reasons that fit each kind of photo', function () {
    foreach (DocumentType::cases() as $type) {
        expect(Review::reasonsFor($type))->not->toBeEmpty();
    }

    expect(Review::reasonsFor(DocumentType::VehiclePhoto))->toContain('Plate not visible')
        ->and(Review::reasonsFor(DocumentType::SelfieWithLicense))->not->toContain('Plate not visible');
});
