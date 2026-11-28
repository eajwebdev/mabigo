<?php

namespace Database\Seeders;

use App\Models\Setting;
use App\Support\Settings;
use Illuminate\Database\Seeder;

/**
 * Writes the defaults from config/mabigo.php into `settings`.
 * Existing rows (changed by an admin) are left untouched.
 */
class SettingsSeeder extends Seeder
{
    public function run(): void
    {
        foreach (Settings::defaults() as $key => $value) {
            Setting::query()->firstOrCreate(['key' => $key], [
                'value' => $value,
                'updated_at' => now(),
            ]);
        }

        Settings::flush();
    }
}
