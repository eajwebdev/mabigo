<?php

namespace Database\Seeders;

use App\Enums\UserRole;
use App\Models\User;
use Illuminate\Database\Seeder;

/**
 * First super admin from .env (ADMIN_EMAIL, ADMIN_PASSWORD).
 * Skipped when ADMIN_PASSWORD is empty, so no account with a blank password is created.
 */
class SuperAdminSeeder extends Seeder
{
    public function run(): void
    {
        $email = config('mabigo.admin.email');
        $password = config('mabigo.admin.password');

        if (blank($email) || blank($password)) {
            $this->command?->warn('SuperAdminSeeder skipped: set ADMIN_EMAIL and ADMIN_PASSWORD in .env, then run `php artisan db:seed --class=SuperAdminSeeder`.');

            return;
        }

        $user = User::query()->firstOrNew(['email' => $email]);
        $user->fill([
            'role' => UserRole::SuperAdmin,
            'name' => $user->name ?: 'MabiGo Super Admin',
            'is_active' => true,
        ]);

        if (! $user->exists) {
            $user->password = $password;
        }

        $user->save();

        $this->command?->info("Super admin ready: {$email}");
    }
}
