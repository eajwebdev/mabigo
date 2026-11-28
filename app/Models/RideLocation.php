<?php

namespace App\Models;

use App\Casts\PointCast;
use App\Support\Geo\Point;
use Illuminate\Database\Eloquent\Model;
use Illuminate\Database\Eloquent\Relations\BelongsTo;

/** @property Point $location */
class RideLocation extends Model
{
    public $timestamps = false;

    protected $fillable = ['ride_id', 'driver_id', 'location', 'accuracy', 'speed', 'bearing', 'recorded_at'];

    protected function casts(): array
    {
        return [
            'location' => PointCast::class,
            'accuracy' => 'float',
            'speed' => 'float',
            'bearing' => 'float',
            'recorded_at' => 'datetime',
        ];
    }

    public function ride(): BelongsTo
    {
        return $this->belongsTo(Ride::class);
    }
}
