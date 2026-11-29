<?php

namespace App\Models;

use App\Enums\VehicleType;
use Illuminate\Database\Eloquent\Model;
use Illuminate\Database\Eloquent\Relations\BelongsTo;

class FareMatrix extends Model
{
    protected $table = 'fare_matrix';

    protected $fillable = ['vehicle_type', 'base_fare', 'per_km', 'minimum_fare', 'effective_from', 'ordinance_no', 'approved_by'];

    protected function casts(): array
    {
        return [
            'vehicle_type' => VehicleType::class,
            'base_fare' => 'float',
            'per_km' => 'float',
            'minimum_fare' => 'float',
            'effective_from' => 'date',
        ];
    }

    public function approver(): BelongsTo
    {
        return $this->belongsTo(User::class, 'approved_by');
    }

    /** The fare row in effect today for a vehicle type. */
    public static function current(VehicleType $type): ?self
    {
        return static::query()
            ->where('vehicle_type', $type->value)
            ->whereDate('effective_from', '<=', today())
            ->orderByDesc('effective_from')
            ->orderByDesc('id')
            ->first();
    }

    public function fareFor(float $km): float
    {
        return round(max($this->minimum_fare, $this->base_fare + $this->per_km * $km), 2);
    }
}
