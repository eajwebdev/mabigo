<?php

use App\Enums\BlockType;
use App\Enums\OtpPurpose;
use Illuminate\Database\Migrations\Migration;
use Illuminate\Database\Schema\Blueprint;
use Illuminate\Support\Facades\Schema;

return new class extends Migration
{
    public function up(): void
    {
        // Passengers do NOT register: one row per device (POST /guest/session).
        Schema::create('guests', function (Blueprint $table) {
            $table->id();
            $table->char('device_uuid', 36)->unique();
            $table->string('name', 150);
            $table->string('phone', 20)->index();
            $table->timestamp('phone_verified_at')->nullable();  // only if require_passenger_otp
            $table->string('fcm_token')->nullable();
            $table->unsignedSmallInteger('no_show_count')->default(0);
            $table->timestamp('blocked_until')->nullable();
            $table->timestamp('last_seen_at')->nullable();
            $table->timestamps();
        });

        Schema::create('otp_codes', function (Blueprint $table) {
            $table->id();
            $table->string('phone', 20);
            $table->enum('purpose', OtpPurpose::values());
            $table->string('code_hash');
            $table->unsignedTinyInteger('attempts')->default(0);
            $table->timestamp('expires_at');
            $table->timestamp('used_at')->nullable();
            $table->timestamp('created_at')->nullable();
            $table->index(['phone', 'purpose']);
        });

        Schema::create('blocked_contacts', function (Blueprint $table) {
            $table->id();
            $table->enum('type', BlockType::values());
            $table->string('value', 64);
            $table->string('reason');
            $table->foreignId('blocked_by')->nullable()->constrained('users')->nullOnDelete();
            $table->timestamp('expires_at')->nullable();          // NULL = permanent
            $table->timestamps();
            $table->unique(['type', 'value']);
        });
    }

    public function down(): void
    {
        Schema::dropIfExists('blocked_contacts');
        Schema::dropIfExists('otp_codes');
        Schema::dropIfExists('guests');
    }
};
