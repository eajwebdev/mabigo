<?php

namespace App\Models;

use App\Casts\PointCast;
use App\Support\Geo\Point;
use Illuminate\Database\Eloquent\Model;
use Illuminate\Database\Eloquent\Relations\BelongsTo;

/** @property Point $location */
class DriverLocation extends Model
{
    public $timestamps = false;

    protected $fillable = ['driver_id', 'location', 'accuracy', 'speed', 'bearing', 'recorded_at', 'received_at'];

    protected function casts(): array
    {
        return [
            'location' => PointCast::class,
            'accuracy' => 'float',
            'speed' => 'float',
            'bearing' => 'float',
            'recorded_at' => 'datetime:Y-m-d\TH:i:s.vP',
            'received_at' => 'datetime:Y-m-d\TH:i:s.vP',
        ];
    }

    protected function serializeDate(\DateTimeInterface $date): string
    {
        return $date->format('Y-m-d\TH:i:s.vP');
    }

    public function driver(): BelongsTo
    {
        return $this->belongsTo(Driver::class);
    }
}
