<?php

namespace App\Models;

use App\Casts\PointCast;
use App\Support\Geo\Point;
use Database\Factories\BarangayFactory;
use Illuminate\Database\Eloquent\Factories\HasFactory;
use Illuminate\Database\Eloquent\Model;
use Illuminate\Database\Eloquent\Relations\HasMany;

/** @property Point $center */
class Barangay extends Model
{
    /** @use HasFactory<BarangayFactory> */
    use HasFactory;

    protected $fillable = ['name', 'center', 'is_active'];

    protected function casts(): array
    {
        return [
            'center' => PointCast::class,
            'is_active' => 'boolean',
        ];
    }

    public function places(): HasMany
    {
        return $this->hasMany(Place::class);
    }

    public function drivers(): HasMany
    {
        return $this->hasMany(Driver::class);
    }

    /** Nearest active barangay center to a point (used as a geocoder fallback). */
    public static function nearestTo(Point $point): ?self
    {
        return static::query()->where('is_active', true)
            ->orderByRaw('ST_Distance_Sphere(center, ST_GeomFromText(?, 4326))', [$point->toWkt()])
            ->first();
    }
}
