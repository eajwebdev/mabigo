<?php

namespace App\Models;

use App\Casts\PointCast;
use App\Support\Geo\Point;
use Illuminate\Database\Eloquent\Model;
use Illuminate\Database\Eloquent\Relations\BelongsTo;

/** @property Point $location */
class Place extends Model
{
    protected $fillable = ['barangay_id', 'name', 'location', 'is_active'];

    protected function casts(): array
    {
        return [
            'location' => PointCast::class,
            'is_active' => 'boolean',
        ];
    }

    public function barangay(): BelongsTo
    {
        return $this->belongsTo(Barangay::class);
    }
}
