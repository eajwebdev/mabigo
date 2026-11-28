<?php

use Illuminate\Database\Migrations\Migration;
use Illuminate\Database\Schema\Blueprint;
use Illuminate\Support\Facades\Schema;

return new class extends Migration
{
    public function up(): void
    {
        // Matching rounds (Prompt 05): round 0 = base radius, each escalation doubles it.
        Schema::table('rides', function (Blueprint $table) {
            $table->unsignedTinyInteger('dispatch_round')->default(0)->after('search_radius_km');
            $table->timestamp('last_dispatched_at')->nullable()->after('dispatch_round');
        });
    }

    public function down(): void
    {
        Schema::table('rides', function (Blueprint $table) {
            $table->dropColumn(['dispatch_round', 'last_dispatched_at']);
        });
    }
};
