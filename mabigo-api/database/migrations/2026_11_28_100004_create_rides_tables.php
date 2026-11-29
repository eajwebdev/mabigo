<?php

use App\Enums\CancelledBy;
use App\Enums\OfferResponse;
use App\Enums\Party;
use App\Enums\ReportStatus;
use App\Enums\ReportType;
use App\Enums\RideStatus;
use App\Enums\SosStatus;
use App\Enums\VehicleType;
use Illuminate\Database\Migrations\Migration;
use Illuminate\Database\Schema\Blueprint;
use Illuminate\Support\Facades\Schema;

return new class extends Migration
{
    public function up(): void
    {
        Schema::create('rides', function (Blueprint $table) {
            $table->id();
            $table->string('code', 12)->unique();                   // e.g. MBG-7K2Q9
            $table->char('share_token', 32)->unique();              // /t/{token}
            $table->foreignId('guest_id')->constrained();
            $table->foreignId('driver_id')->nullable()->constrained();
            $table->enum('vehicle_type', VehicleType::values());
            $table->enum('status', RideStatus::values())->default(RideStatus::Searching->value);
            $table->geography('pickup', 'point', 4326);
            $table->string('pickup_address')->nullable();
            $table->string('pickup_details')->nullable();           // landmark typed by passenger
            $table->geography('dropoff', 'point', 4326);
            $table->unsignedInteger('dropoff_barangay_id')->nullable()->index();
            $table->unsignedInteger('dropoff_place_id')->nullable()->index();
            $table->string('dropoff_details')->nullable();
            $table->unsignedTinyInteger('passenger_count')->default(1);
            $table->string('note')->nullable();
            $table->decimal('est_distance_km', 6, 2)->nullable();
            $table->decimal('fare_estimate', 8, 2)->nullable();
            $table->decimal('search_radius_km', 5, 2)->nullable();
            $table->timestamp('accepted_at')->nullable();
            $table->timestamp('arrived_at')->nullable();
            $table->timestamp('started_at')->nullable();
            $table->timestamp('completed_at')->nullable();
            $table->timestamp('cancelled_at')->nullable();
            $table->enum('cancelled_by', CancelledBy::values())->nullable();
            $table->string('cancel_reason')->nullable();
            $table->timestamps();

            $table->index(['status', 'created_at'], 'idx_rides_status');
            $table->index(['guest_id', 'status'], 'idx_rides_guest');
            $table->index(['driver_id', 'status'], 'idx_rides_driver');
            $table->spatialIndex('pickup');
            $table->foreign('dropoff_barangay_id')->references('id')->on('barangays');
            $table->foreign('dropoff_place_id')->references('id')->on('places');
        });

        Schema::create('ride_offers', function (Blueprint $table) {
            $table->id();
            $table->foreignId('ride_id')->constrained()->cascadeOnDelete();
            $table->foreignId('driver_id')->constrained()->cascadeOnDelete();
            $table->decimal('distance_km', 6, 2)->nullable();
            $table->timestamp('sent_at');
            $table->enum('response', OfferResponse::values())->default(OfferResponse::Pending->value);
            $table->timestamp('responded_at')->nullable();
            $table->unique(['ride_id', 'driver_id']);
            $table->index(['driver_id', 'response']);
        });

        // Trip breadcrumb (retention: 90 days).
        Schema::create('ride_locations', function (Blueprint $table) {
            $table->id();
            $table->foreignId('ride_id')->constrained()->cascadeOnDelete();
            $table->foreignId('driver_id')->constrained()->cascadeOnDelete();
            $table->geography('location', 'point', 4326);
            $table->decimal('accuracy', 6, 1)->nullable();
            $table->decimal('speed', 6, 2)->nullable();
            $table->decimal('bearing', 5, 1)->nullable();
            $table->timestamp('recorded_at', 3);
            $table->index(['ride_id', 'recorded_at']);
            $table->index('recorded_at');
        });

        Schema::create('ratings', function (Blueprint $table) {
            $table->id();
            $table->foreignId('ride_id')->unique()->constrained()->cascadeOnDelete();
            $table->foreignId('driver_id')->constrained()->cascadeOnDelete();
            $table->foreignId('guest_id')->constrained()->cascadeOnDelete();
            $table->unsignedTinyInteger('score');                   // 1..5
            $table->string('comment', 500)->nullable();
            $table->timestamp('created_at')->nullable();
        });

        Schema::create('reports', function (Blueprint $table) {
            $table->id();
            $table->foreignId('ride_id')->constrained()->cascadeOnDelete();
            $table->enum('reporter', Party::values());
            $table->enum('type', ReportType::values());
            $table->string('details', 500)->nullable();
            $table->enum('status', ReportStatus::values())->default(ReportStatus::Open->value);
            $table->foreignId('handled_by')->nullable()->constrained('users')->nullOnDelete();
            $table->timestamps();
        });

        Schema::create('sos_alerts', function (Blueprint $table) {
            $table->id();
            $table->foreignId('ride_id')->nullable()->constrained()->nullOnDelete();
            $table->enum('raised_by', Party::values());
            $table->foreignId('guest_id')->nullable()->constrained()->nullOnDelete();
            $table->foreignId('driver_id')->nullable()->constrained()->nullOnDelete();
            $table->geography('location', 'point', 4326);
            $table->enum('status', SosStatus::values())->default(SosStatus::Open->value);
            $table->foreignId('handled_by')->nullable()->constrained('users')->nullOnDelete();
            $table->string('handled_note', 500)->nullable();
            $table->timestamps();
            $table->index(['status', 'created_at']);
        });
    }

    public function down(): void
    {
        Schema::dropIfExists('sos_alerts');
        Schema::dropIfExists('reports');
        Schema::dropIfExists('ratings');
        Schema::dropIfExists('ride_locations');
        Schema::dropIfExists('ride_offers');
        Schema::dropIfExists('rides');
    }
};
