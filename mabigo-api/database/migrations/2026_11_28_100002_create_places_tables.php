<?php

use Illuminate\Database\Migrations\Migration;
use Illuminate\Database\Schema\Blueprint;
use Illuminate\Support\Facades\Schema;

return new class extends Migration
{
    public function up(): void
    {
        Schema::create('barangays', function (Blueprint $table) {
            $table->increments('id');
            $table->string('name', 100)->unique();
            $table->geography('center', 'point', 4326);
            $table->boolean('is_active')->default(true);
            $table->timestamps();
            $table->spatialIndex('center');
        });

        // Common drop-off landmarks (Municipal Hall, public market, schools).
        Schema::create('places', function (Blueprint $table) {
            $table->increments('id');
            $table->unsignedInteger('barangay_id');
            $table->string('name', 150);
            $table->geography('location', 'point', 4326);
            $table->boolean('is_active')->default(true);
            $table->timestamps();
            $table->spatialIndex('location');
            $table->foreign('barangay_id')->references('id')->on('barangays');
        });
    }

    public function down(): void
    {
        Schema::dropIfExists('places');
        Schema::dropIfExists('barangays');
    }
};
