<?php

use App\Enums\UserRole;
use Illuminate\Database\Migrations\Migration;
use Illuminate\Database\Schema\Blueprint;
use Illuminate\Support\Facades\Schema;

return new class extends Migration
{
    public function up(): void
    {
        // Admin and driver logins. Passengers are `guests` (no account).
        Schema::create('users', function (Blueprint $table) {
            $table->id();
            $table->enum('role', UserRole::values());
            $table->string('name', 150);
            $table->string('email', 190)->nullable()->unique();   // admins
            $table->string('phone', 20)->nullable()->unique();    // drivers, +639XXXXXXXXX
            $table->timestamp('phone_verified_at')->nullable();
            $table->string('password')->nullable();               // admins only; drivers use OTP
            $table->string('fcm_token')->nullable();
            $table->boolean('is_active')->default(true);
            $table->rememberToken();
            $table->timestamps();
        });

        Schema::create('password_reset_tokens', function (Blueprint $table) {
            $table->string('email')->primary();
            $table->string('token');
            $table->timestamp('created_at')->nullable();
        });

        Schema::create('sessions', function (Blueprint $table) {
            $table->string('id')->primary();
            $table->foreignId('user_id')->nullable()->index();
            $table->string('ip_address', 45)->nullable();
            $table->text('user_agent')->nullable();
            $table->longText('payload');
            $table->integer('last_activity')->index();
        });
    }

    public function down(): void
    {
        Schema::dropIfExists('users');
        Schema::dropIfExists('password_reset_tokens');
        Schema::dropIfExists('sessions');
    }
};
