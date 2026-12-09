<?php

use Illuminate\Database\Migrations\Migration;
use Illuminate\Database\Schema\Blueprint;
use Illuminate\Support\Facades\Schema;

/**
 * Every APK ever published (passenger and driver), kept for tracing. The newest one that is not
 * withdrawn is offered on the landing page; apps older than the newest "required" one must update.
 */
return new class extends Migration
{
    public function up(): void
    {
        Schema::create('app_releases', function (Blueprint $table) {
            $table->id();
            $table->string('app', 20);                       // passenger | driver
            $table->unsignedInteger('version_code');         // Android versionCode, read from the APK
            $table->string('version_name', 30);              // e.g. 1.0.2
            $table->string('path');                          // on the private `apks` disk
            $table->string('filename');                      // name the phone saves it as
            $table->unsignedBigInteger('size');
            $table->char('sha256', 64);
            $table->text('notes')->nullable();               // "What's new", shown in the app and on the site
            $table->boolean('is_required')->default(true);   // older apps must update before use
            $table->foreignId('uploaded_by')->nullable()->constrained('users')->nullOnDelete();
            $table->timestamp('withdrawn_at')->nullable();   // pulled back (bad build); still kept
            $table->unsignedInteger('download_count')->default(0);
            $table->timestamps();

            $table->unique(['app', 'version_code']);
            $table->index(['app', 'withdrawn_at']);
        });
    }

    public function down(): void
    {
        Schema::dropIfExists('app_releases');
    }
};
