<?php

namespace Database\Seeders;

use Illuminate\Database\Seeder;

class DatabaseSeeder extends Seeder
{
    public function run(): void
    {
        $this->call([
            SettingsSeeder::class,
            BarangaySeeder::class,
            FareMatrixSeeder::class,
            SuperAdminSeeder::class,
        ]);

        // Demo drivers and rides only on local machines, never in production.
        if (app()->environment('local')) {
            $this->call(DemoSeeder::class);
        }
    }
}
