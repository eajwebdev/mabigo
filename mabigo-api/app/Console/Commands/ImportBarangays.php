<?php

namespace App\Console\Commands;

use App\Models\AuditLog;
use App\Models\Barangay;
use App\Support\Geo\Point;
use App\Support\Settings;
use Illuminate\Console\Command;
use Illuminate\Support\Facades\Cache;
use Illuminate\Support\Facades\DB;

/**
 * Prompt 11: replace the placeholder barangays with the official LGU list.
 *
 * CSV with a header row: name,lat,lng   (decimal degrees, WGS84)
 *   php artisan mabigo:import-barangays storage/app/private/barangays-official.csv --dry-run
 *   php artisan mabigo:import-barangays storage/app/private/barangays-official.csv
 * Barangays not in the file are deactivated (never deleted: rides keep their history).
 */
class ImportBarangays extends Command
{
    protected $signature = 'mabigo:import-barangays {file} {--dry-run}';

    protected $description = 'Import the official LGU barangay list with center coordinates';

    public function handle(): int
    {
        $path = $this->argument('file');
        if (! is_file($path) || ! ($fh = fopen($path, 'r'))) {
            $this->error("Cannot read {$path}");

            return self::FAILURE;
        }

        $header = array_map(fn ($h) => strtolower(trim((string) $h)), fgetcsv($fh) ?: []);
        if (array_diff(['name', 'lat', 'lng'], $header)) {
            $this->error('The CSV needs a header row: name,lat,lng');

            return self::FAILURE;
        }

        $rows = [];
        $line = 1;
        while (($cols = fgetcsv($fh)) !== false) {
            $line++;
            $r = array_combine($header, array_pad($cols, count($header), null));
            $name = trim((string) $r['name']);
            if ($name === '') {
                continue;
            }
            if (! is_numeric($r['lat']) || ! is_numeric($r['lng'])) {
                $this->error("Line {$line}: invalid coordinates for {$name}");

                return self::FAILURE;
            }
            $rows[$name] = Point::make((float) $r['lat'], (float) $r['lng']);
        }
        fclose($fh);

        $area = Settings::serviceArea();
        foreach ($rows as $name => $p) {
            if ($p->lat < $area['south'] || $p->lat > $area['north'] || $p->lng < $area['west'] || $p->lng > $area['east']) {
                $this->warn("{$name} ({$p->lat}, {$p->lng}) is outside the service area (Admin > Settings); check the coordinates or widen the area.");
            }
        }

        $existing = Barangay::query()->pluck('name')->all();
        $new = array_diff(array_keys($rows), $existing);
        $gone = array_diff($existing, array_keys($rows));

        $this->table(['Barangays in file', 'New', 'Updated', 'Deactivated'], [[count($rows), count($new), count($rows) - count($new), count($gone)]]);
        if ($gone) {
            $this->line('Will deactivate: '.implode(', ', $gone));
        }

        if ($this->option('dry-run')) {
            $this->info('Dry run: nothing saved.');

            return self::SUCCESS;
        }

        DB::transaction(function () use ($rows, $gone) {
            foreach ($rows as $name => $point) {
                Barangay::query()->updateOrCreate(['name' => $name], ['center' => $point, 'is_active' => true]);
            }
            Barangay::query()->whereIn('name', $gone)->update(['is_active' => false]);
        });

        Cache::forget('api.barangays');
        AuditLog::record('barangays.imported', null, ['count' => count($rows), 'deactivated' => array_values($gone)], null);
        $this->info('Imported '.count($rows).' barangays.');

        return self::SUCCESS;
    }
}
