<?php

use App\Enums\DocumentStatus;
use App\Enums\DocumentType;
use App\Enums\DriverStatus;
use App\Enums\VehicleType;
use Illuminate\Database\Migrations\Migration;
use Illuminate\Database\Schema\Blueprint;
use Illuminate\Support\Facades\Schema;

return new class extends Migration
{
    public function up(): void
    {
        // Drivers must be approved by an admin before going online (Brief 3.2).
        Schema::create('drivers', function (Blueprint $table) {
            $table->id();
            $table->foreignId('user_id')->unique()->constrained('users')->cascadeOnDelete();
            $table->enum('status', DriverStatus::values())->default(DriverStatus::Draft->value);
            $table->string('status_reason')->nullable();
            // personal
            $table->string('full_name', 150)->nullable();
            $table->date('birthdate')->nullable();                 // must be 18+
            $table->unsignedInteger('barangay_id')->nullable()->index();
            $table->string('address')->nullable();
            $table->string('emergency_contact_name', 150)->nullable();
            $table->string('emergency_contact_phone', 20)->nullable();
            // vehicle
            $table->enum('vehicle_type', VehicleType::values())->nullable();
            $table->string('plate_no', 20)->nullable();
            $table->string('body_no', 20)->nullable();
            $table->string('vehicle_make', 60)->nullable();
            $table->string('vehicle_color', 30)->nullable();
            // driver's license (required)
            $table->string('license_no', 30)->nullable()->unique();
            $table->date('license_expires_at')->nullable()->index();
            $table->string('license_restriction_codes', 30)->nullable();
            // LGU permit (optional unless require_lgu_permit)
            $table->string('lgu_permit_no', 40)->nullable();
            // consent
            $table->timestamp('consent_tracking_at')->nullable();
            $table->timestamp('consent_privacy_at')->nullable();
            // approval
            $table->timestamp('submitted_at')->nullable();
            $table->timestamp('approved_at')->nullable();
            $table->foreignId('approved_by')->nullable()->constrained('users')->nullOnDelete();
            // live state / tracking
            $table->boolean('is_online')->default(false);
            $table->boolean('on_ride')->default(false);
            $table->geography('location', 'point', 4326);          // POINT(0 0) until first fix
            $table->timestamp('location_at')->nullable();
            $table->decimal('location_accuracy', 6, 1)->nullable();
            $table->decimal('rating_avg', 3, 2)->default(0);
            $table->unsignedInteger('rating_count')->default(0);
            $table->timestamps();

            $table->index(['status', 'is_online', 'on_ride', 'vehicle_type'], 'idx_drivers_avail');
            $table->spatialIndex('location');
            $table->foreign('barangay_id')->references('id')->on('barangays');
        });

        Schema::create('driver_documents', function (Blueprint $table) {
            $table->id();
            $table->foreignId('driver_id')->constrained()->cascadeOnDelete();
            $table->enum('type', DocumentType::values());
            $table->string('path');                                 // private `documents` disk
            $table->enum('status', DocumentStatus::values())->default(DocumentStatus::Pending->value);
            $table->string('reject_reason')->nullable();
            $table->foreignId('reviewed_by')->nullable()->constrained('users')->nullOnDelete();
            $table->timestamp('reviewed_at')->nullable();
            $table->timestamps();
            $table->unique(['driver_id', 'type']);                  // latest upload per type
        });

        Schema::create('driver_status_logs', function (Blueprint $table) {
            $table->id();
            $table->foreignId('driver_id')->constrained()->cascadeOnDelete();
            $table->string('from_status', 20)->nullable();
            $table->string('to_status', 20);
            $table->string('reason')->nullable();
            $table->foreignId('changed_by')->nullable()->constrained('users')->nullOnDelete(); // NULL = system
            $table->timestamp('created_at')->nullable();
            $table->index(['driver_id', 'created_at']);
        });

        // Tracking of EVERY online driver (retention: 30 days).
        Schema::create('driver_locations', function (Blueprint $table) {
            $table->id();
            $table->foreignId('driver_id')->constrained()->cascadeOnDelete();
            $table->geography('location', 'point', 4326);
            $table->decimal('accuracy', 6, 1)->nullable();
            $table->decimal('speed', 6, 2)->nullable();             // m/s
            $table->decimal('bearing', 5, 1)->nullable();
            $table->timestamp('recorded_at', 3);                    // device time
            $table->timestamp('received_at', 3);                    // server time
            $table->unique(['driver_id', 'recorded_at']);
            $table->index('recorded_at');
        });
    }

    public function down(): void
    {
        Schema::dropIfExists('driver_locations');
        Schema::dropIfExists('driver_status_logs');
        Schema::dropIfExists('driver_documents');
        Schema::dropIfExists('drivers');
    }
};
