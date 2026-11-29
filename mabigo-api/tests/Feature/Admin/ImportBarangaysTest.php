<?php

use App\Models\Barangay;
use App\Support\Geo\Point;

it('imports the official barangay list and deactivates the rest', function () {
    Barangay::factory()->create(['name' => 'Old Placeholder']);
    Barangay::factory()->create(['name' => 'Poblacion', 'center' => Point::make(9.70, 122.90)]);
    $csv = tempnam(sys_get_temp_dir(), 'brgy');
    file_put_contents($csv, "name,lat,lng\nPoblacion,9.7311,122.9244\nBagtic,9.7555,122.9011\n");

    $this->artisan('mabigo:import-barangays', ['file' => $csv, '--dry-run' => true])->assertSuccessful();
    expect(Barangay::query()->where('name', 'Bagtic')->exists())->toBeFalse();

    $this->artisan('mabigo:import-barangays', ['file' => $csv])->assertSuccessful();

    expect(Barangay::query()->where('name', 'Poblacion')->first()->center->lat)->toBe(9.7311)
        ->and(Barangay::query()->where('name', 'Bagtic')->first()->is_active)->toBeTrue()
        ->and(Barangay::query()->where('name', 'Old Placeholder')->first()->is_active)->toBeFalse();

    unlink($csv);
});

it('refuses a file without the right header', function () {
    $csv = tempnam(sys_get_temp_dir(), 'brgy');
    file_put_contents($csv, "barangay,latitude\nX,9\n");

    $this->artisan('mabigo:import-barangays', ['file' => $csv])->assertFailed();
    unlink($csv);
});
