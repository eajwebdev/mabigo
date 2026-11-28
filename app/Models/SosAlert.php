<?php

namespace App\Models;

use App\Casts\PointCast;
use App\Enums\Party;
use App\Enums\SosStatus;
use App\Support\Geo\Point;
use Illuminate\Database\Eloquent\Model;
use Illuminate\Database\Eloquent\Relations\BelongsTo;

/** @property Point $location */
class SosAlert extends Model
{
    protected $fillable = ['ride_id', 'raised_by', 'guest_id', 'driver_id', 'location', 'status', 'handled_by', 'handled_note'];

    protected function casts(): array
    {
        return [
            'raised_by' => Party::class,
            'status' => SosStatus::class,
            'location' => PointCast::class,
        ];
    }

    public function ride(): BelongsTo
    {
        return $this->belongsTo(Ride::class);
    }

    public function guest(): BelongsTo
    {
        return $this->belongsTo(Guest::class);
    }

    public function driver(): BelongsTo
    {
        return $this->belongsTo(Driver::class);
    }

    public function handler(): BelongsTo
    {
        return $this->belongsTo(User::class, 'handled_by');
    }
}
