<?php

namespace Database\Seeders;

use App\Models\Barangay;
use App\Models\Place;
use App\Support\Geo\Point;
use Illuminate\Database\Seeder;

/**
 * TODO: replace with official LGU list + coordinates (Prompt 11).
 *
 * The names below are the commonly listed barangays of Mabinay, Negros
 * Oriental; the centre coordinates are PLACEHOLDERS spread around the
 * Poblacion so the map and nearest-barangay fallback work during
 * development. Do not use them for real dispatch.
 */
class BarangaySeeder extends Seeder
{
    /** Approximate Poblacion centre (placeholder). */
    private const POBLACION = [9.7340, 122.9260];

    /** @var list<string> */
    public const NAMES = [
        'Abis', 'Arebasore', 'Bagtic', 'Banban', 'Barras', 'Bato', 'Bugnay', 'Bulibulihan',
        'Bulwang', 'Campanun-an', 'Canggohob', 'Cansal-ing', 'Dagbasan', 'Dahile', 'Hagtu',
        'Himocdongon', 'Inapoy', 'Lamdas', 'Lumbangan', 'Luyang', 'Manlingay', 'Mayaposi',
        'Napasu-an', 'New Namangka', 'Old Namangka', 'Pandanon', 'Paniabonan', 'Pantao',
        'Poblacion', 'Samac', 'Tadlong', 'Tara',
    ];

    public function run(): void
    {
        $others = array_values(array_diff(self::NAMES, ['Poblacion']));

        Barangay::query()->updateOrCreate(['name' => 'Poblacion'], [
            'center' => Point::make(...self::POBLACION),
            'is_active' => true,
        ]);

        // Placeholder: place the rest on a spiral 2–14 km around the Poblacion.
        foreach ($others as $i => $name) {
            $angle = deg2rad($i * 137.5);
            $km = 2 + 12 * ($i + 1) / count($others);
            $lat = self::POBLACION[0] + ($km / 111.32) * sin($angle);
            $lng = self::POBLACION[1] + ($km / (111.32 * cos(deg2rad(self::POBLACION[0])))) * cos($angle);

            Barangay::query()->updateOrCreate(['name' => $name], [
                'center' => Point::make(round($lat, 6), round($lng, 6)),
                'is_active' => true,
            ]);
        }

        $this->seedPlaces();
    }

    /** TODO: confirm landmarks and exact pins with the LGU. */
    private function seedPlaces(): void
    {
        $poblacion = Barangay::query()->where('name', 'Poblacion')->firstOrFail();
        [$lat, $lng] = self::POBLACION;

        $places = [
            'Mabinay Municipal Hall' => [0.0000, 0.0000],
            'Mabinay Public Market' => [0.0015, 0.0012],
            'Mabinay Bus Terminal' => [0.0022, -0.0010],
            'Mabinay Rural Health Unit' => [-0.0012, 0.0016],
            'Mabinay National High School' => [-0.0030, 0.0025],
            'Mabinay Central Elementary School' => [0.0028, 0.0030],
            'Mabinay Parish Church' => [0.0006, -0.0018],
        ];

        foreach ($places as $name => [$dLat, $dLng]) {
            Place::query()->updateOrCreate(['name' => $name], [
                'barangay_id' => $poblacion->id,
                'location' => Point::make($lat + $dLat, $lng + $dLng),
                'is_active' => true,
            ]);
        }
    }
}
