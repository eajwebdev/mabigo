<?php

namespace App\Models;

use App\Casts\PointCast;
use App\Enums\CancelledBy;
use App\Enums\RideStatus;
use App\Enums\VehicleType;
use App\Support\Geo\Point;
use Database\Factories\RideFactory;
use Illuminate\Database\Eloquent\Builder;
use Illuminate\Database\Eloquent\Factories\HasFactory;
use Illuminate\Database\Eloquent\Model;
use Illuminate\Database\Eloquent\Relations\BelongsTo;
use Illuminate\Database\Eloquent\Relations\HasMany;
use Illuminate\Database\Eloquent\Relations\HasOne;
use Illuminate\Support\Str;

/**
 * @property RideStatus $status
 * @property VehicleType $vehicle_type
 * @property Point $pickup
 * @property Point $dropoff
 */
class Ride extends Model
{
    /** @use HasFactory<RideFactory> */
    use HasFactory;

    protected $fillable = [
        'code', 'share_token', 'guest_id', 'driver_id', 'vehicle_type', 'status',
        'pickup', 'pickup_address', 'pickup_details',
        'dropoff', 'dropoff_barangay_id', 'dropoff_place_id', 'dropoff_details',
        'passenger_count', 'note', 'est_distance_km', 'fare_estimate', 'search_radius_km',
        'accepted_at', 'arrived_at', 'started_at', 'completed_at', 'cancelled_at',
        'cancelled_by', 'cancel_reason',
    ];

    protected $hidden = ['share_token'];

    protected function casts(): array
    {
        return [
            'status' => RideStatus::class,
            'vehicle_type' => VehicleType::class,
            'cancelled_by' => CancelledBy::class,
            'pickup' => PointCast::class,
            'dropoff' => PointCast::class,
            'passenger_count' => 'integer',
            'est_distance_km' => 'float',
            'fare_estimate' => 'float',
            'search_radius_km' => 'float',
            'dispatch_round' => 'integer',
            'last_dispatched_at' => 'datetime',
            'accepted_at' => 'datetime',
            'arrived_at' => 'datetime',
            'started_at' => 'datetime',
            'completed_at' => 'datetime',
            'cancelled_at' => 'datetime',
        ];
    }

    protected static function booted(): void
    {
        static::creating(function (Ride $ride) {
            $ride->code ??= static::generateCode();
            $ride->share_token ??= Str::random(32);
        });
    }

    public static function generateCode(): string
    {
        // No 0/O/1/I to avoid confusion when read over the phone.
        $alphabet = '23456789ABCDEFGHJKLMNPQRSTUVWXYZ';

        do {
            $code = 'MBG-';
            for ($i = 0; $i < 5; $i++) {
                $code .= $alphabet[random_int(0, strlen($alphabet) - 1)];
            }
        } while (static::query()->where('code', $code)->exists());

        return $code;
    }

    // ---------------------------------------------------------------- relations

    public function guest(): BelongsTo
    {
        return $this->belongsTo(Guest::class);
    }

    public function driver(): BelongsTo
    {
        return $this->belongsTo(Driver::class);
    }

    public function dropoffBarangay(): BelongsTo
    {
        return $this->belongsTo(Barangay::class, 'dropoff_barangay_id');
    }

    public function dropoffPlace(): BelongsTo
    {
        return $this->belongsTo(Place::class, 'dropoff_place_id');
    }

    public function offers(): HasMany
    {
        return $this->hasMany(RideOffer::class);
    }

    public function locations(): HasMany
    {
        return $this->hasMany(RideLocation::class)->orderBy('recorded_at');
    }

    public function rating(): HasOne
    {
        return $this->hasOne(Rating::class);
    }

    public function reports(): HasMany
    {
        return $this->hasMany(Report::class);
    }

    public function sosAlerts(): HasMany
    {
        return $this->hasMany(SosAlert::class);
    }

    // ------------------------------------------------------------------- scopes

    /** @param Builder<Ride> $query */
    public function scopeActive(Builder $query): void
    {
        $query->whereIn('rides.status', RideStatus::activeValues());
    }

    // ------------------------------------------------------------------ helpers

    public function isActive(): bool
    {
        return $this->status->isActive();
    }

    public function shareUrl(): string
    {
        return url('/t/'.$this->share_token);
    }
}
