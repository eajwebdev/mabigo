<?php

use Illuminate\Database\Migrations\Migration;
use Illuminate\Database\Schema\Blueprint;
use Illuminate\Support\Facades\Schema;

return new class extends Migration
{
    public function up(): void
    {
        // Public profile thumbnail (public disk); the full-size photo stays on the private documents disk.
        Schema::table('drivers', function (Blueprint $table) {
            $table->string('photo_path')->nullable()->after('vehicle_color');
        });
    }

    public function down(): void
    {
        Schema::table('drivers', function (Blueprint $table) {
            $table->dropColumn('photo_path');
        });
    }
};
