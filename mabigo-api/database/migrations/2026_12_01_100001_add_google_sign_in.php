<?php

use Illuminate\Database\Migrations\Migration;
use Illuminate\Database\Schema\Blueprint;
use Illuminate\Support\Facades\Schema;

/** Optional Google sign-in for drivers (users) and passengers (guests). */
return new class extends Migration
{
    public function up(): void
    {
        Schema::table('users', function (Blueprint $table) {
            $table->string('google_sub', 64)->nullable()->unique()->after('password');
            $table->string('google_email', 190)->nullable()->after('google_sub');
        });

        Schema::table('guests', function (Blueprint $table) {
            // Not unique: one Google account can be used on several phones (one guest per device).
            $table->string('google_sub', 64)->nullable()->index()->after('phone_verified_at');
            $table->string('google_email', 190)->nullable()->after('google_sub');
        });
    }

    public function down(): void
    {
        Schema::table('users', fn (Blueprint $table) => $table->dropColumn(['google_sub', 'google_email']));
        Schema::table('guests', fn (Blueprint $table) => $table->dropColumn(['google_sub', 'google_email']));
    }
};
