<?php

namespace App\Models;

use App\Casts\PointCast;
use App\Enums\DocumentStatus;
use App\Enums\DocumentType;
use App\Enums\DriverStatus;
use App\Enums\RideStatus;
use App\Enums\VehicleType;
use App\Support\Geo\BoundingBox;
use App\Support\Geo\Point;
use App\Support\Settings;
use Database\Factories\DriverFactory;
use Illuminate\Database\Eloquent\Builder;
use Illuminate\Database\Eloquent\Factories\HasFactory;
use Illuminate\Database\Eloquent\Model;
use Illuminate\Database\Eloquent\Relations\BelongsTo;
use Illuminate\Database\Eloquent\Relations\HasMany;

/**
 * @property DriverStatus $status
 * @property VehicleType|null $vehicle_type
 * @property Point $location
 * @property float|null $distance_m set by scopeNearest()
 */
class Driver extends Model
{
    /** @use HasFactory<DriverFactory> */
    use HasFactory;

    protected $fillable = [
        'user_id', 'status', 'status_reason',
        'full_name', 'birthdate', 'barangay_id', 'address',
        'emergency_contact_name', 'emergency_contact_phone',
        'vehicle_type', 'plate_no', 'body_no', 'vehicle_make', 'vehicle_color', 'photo_path',
        'license_no', 'license_expires_at', 'license_restriction_codes',
        'lgu_permit_no', 'consent_tracking_at', 'consent_privacy_at',
        'submitted_at', 'approved_at', 'approved_by',
        'is_online', 'on_ride', 'location', 'location_at', 'location_accuracy',
        'rating_avg', 'rating_count',
    ];

    protected $attributes = [
        'is_online' => false,
        'on_ride' => false,
    ];

    protected function casts(): array
    {
        return [
            'status' => DriverStatus::class,
            'vehicle_type' => VehicleType::class,
            'birthdate' => 'date',
            'license_expires_at' => 'date',
            'consent_tracking_at' => 'datetime',
            'consent_privacy_at' => 'datetime',
            'submitted_at' => 'datetime',
            'approved_at' => 'datetime',
            'is_online' => 'boolean',
            'on_ride' => 'boolean',
            'location' => PointCast::class,
            'location_at' => 'datetime',
            'location_accuracy' => 'float',
            'rating_avg' => 'float',
            'rating_count' => 'integer',
        ];
    }

    protected static function booted(): void
    {
        static::creating(function (Driver $driver) {
            $driver->location ??= Point::zero();
        });
    }

    // ---------------------------------------------------------------- relations

    public function user(): BelongsTo
    {
        return $this->belongsTo(User::class);
    }

    public function barangay(): BelongsTo
    {
        return $this->belongsTo(Barangay::class);
    }

    public function approver(): BelongsTo
    {
        return $this->belongsTo(User::class, 'approved_by');
    }

    public function documents(): HasMany
    {
        return $this->hasMany(DriverDocument::class);
    }

    public function statusLogs(): HasMany
    {
        return $this->hasMany(DriverStatusLog::class)->latest('id');
    }

    public function locations(): HasMany
    {
        return $this->hasMany(DriverLocation::class);
    }

    public function rides(): HasMany
    {
        return $this->hasMany(Ride::class);
    }

    public function offers(): HasMany
    {
        return $this->hasMany(RideOffer::class);
    }

    public function ratings(): HasMany
    {
        return $this->hasMany(Rating::class);
    }

    // ------------------------------------------------------------------- scopes

    /**
     * Drivers who may receive a booking right now:
     * approved, online, not on a ride, license not expired.
     *
     * @param  Builder<Driver>  $query
     */
    public function scopeAvailable(Builder $query, VehicleType|string|null $type = null): void
    {
        $query->where('drivers.status', DriverStatus::Approved->value)
            ->where('drivers.is_online', true)
            ->where('drivers.on_ride', false)
            ->where('drivers.license_expires_at', '>=', today()->toDateString());

        if ($type !== null) {
            $query->where('drivers.vehicle_type', $type instanceof VehicleType ? $type->value : $type);
        }
    }

    /**
     * Drivers within $km of a point, nearest first. Uses the spatial index
     * through an MBRContains bounding-box prefilter, then exact
     * ST_Distance_Sphere. Adds a `distance_m` column.
     *
     * @param  Builder<Driver>  $query
     */
    public function scopeNearest(Builder $query, float $lat, float $lng, float $km): void
    {
        $center = Point::make($lat, $lng);
        $box = BoundingBox::around($center, $km);

        if ($query->getQuery()->columns === null) {
            $query->select('drivers.*');
        }

        $query->selectRaw('ST_Distance_Sphere(drivers.location, ST_GeomFromText(?, 4326)) AS distance_m', [$center->toWkt()])
            ->whereRaw('MBRContains(ST_GeomFromText(?, 4326), drivers.location)', [$box->toWkt()])
            ->whereRaw('ST_Distance_Sphere(drivers.location, ST_GeomFromText(?, 4326)) <= ?', [$center->toWkt(), $km * 1000])
            ->orderBy('distance_m');
    }

    /** @param  Builder<Driver>  $query */
    public function scopeOnline(Builder $query): void
    {
        $query->where('drivers.is_online', true);
    }

    /** @param  Builder<Driver>  $query */
    public function scopeStatus(Builder $query, DriverStatus $status): void
    {
        $query->where('drivers.status', $status->value);
    }

    // ------------------------------------------------------------------ helpers

    public function isApproved(): bool
    {
        return $this->status === DriverStatus::Approved;
    }

    public function licenseExpired(): bool
    {
        return $this->license_expires_at === null || $this->license_expires_at->lt(today());
    }

    public function displayName(): string
    {
        return $this->full_name ?: ($this->user?->name ?? 'Driver #'.$this->id);
    }

    public function vehicleNumber(): ?string
    {
        return $this->vehicle_type === VehicleType::Pedicab ? ($this->body_no ?: $this->plate_no) : $this->plate_no;
    }

    /** @return list<DocumentType> */
    public function requiredDocumentTypes(): array
    {
        return DocumentType::requiredFor($this->vehicle_type, Settings::bool('require_lgu_permit'));
    }

    /** @return list<DocumentType> required documents not uploaded yet */
    public function missingDocumentTypes(): array
    {
        $uploaded = $this->documents()->pluck('type')->map(fn ($t) => $t instanceof DocumentType ? $t : DocumentType::from($t));

        return array_values(array_filter(
            $this->requiredDocumentTypes(),
            fn (DocumentType $type) => ! $uploaded->contains($type),
        ));
    }

    public function allRequiredDocumentsAccepted(): bool
    {
        $accepted = $this->documents()->where('status', DocumentStatus::Accepted->value)->pluck('type')
            ->map(fn ($t) => $t instanceof DocumentType ? $t : DocumentType::from($t));

        foreach ($this->requiredDocumentTypes() as $type) {
            if (! $accepted->contains($type)) {
                return false;
            }
        }

        return true;
    }

    public function activeRide(): ?Ride
    {
        return $this->rides()->whereIn('status', [
            RideStatus::Accepted->value, RideStatus::Arrived->value, RideStatus::OnTrip->value,
        ])->latest('id')->first();
    }

    public function profilePhoto(): ?DriverDocument
    {
        return $this->documents()->where('type', DocumentType::ProfilePhoto->value)->first();
    }
}
