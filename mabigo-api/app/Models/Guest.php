<?php

namespace App\Models;

use App\Enums\RideStatus;
use Database\Factories\GuestFactory;
use Illuminate\Database\Eloquent\Factories\HasFactory;
use Illuminate\Database\Eloquent\Relations\HasMany;
use Illuminate\Foundation\Auth\User as Authenticatable;
use Illuminate\Notifications\Notifiable;
use Laravel\Sanctum\HasApiTokens;

/**
 * A passenger device. No account, no password (Brief 3.1).
 * Authenticatable only so Sanctum guest tokens resolve to this model.
 */
class Guest extends Authenticatable
{
    /** @use HasFactory<GuestFactory> */
    use HasApiTokens, HasFactory, Notifiable;

    protected $fillable = [
        'device_uuid',
        'name',
        'phone',
        'phone_verified_at',
        'google_sub',
        'google_email',
        'fcm_token',
        'no_show_count',
        'blocked_until',
        'last_seen_at',
    ];

    protected $hidden = ['fcm_token', 'google_sub'];

    protected function casts(): array
    {
        return [
            'phone_verified_at' => 'datetime',
            'blocked_until' => 'datetime',
            'last_seen_at' => 'datetime',
            'no_show_count' => 'integer',
        ];
    }

    public function rides(): HasMany
    {
        return $this->hasMany(Ride::class);
    }

    public function activeRide(): ?Ride
    {
        return $this->rides()->whereIn('status', RideStatus::activeValues())->latest('id')->first();
    }

    public function isTemporarilyBlocked(): bool
    {
        return $this->blocked_until !== null && $this->blocked_until->isFuture();
    }

    public function getAuthPassword(): string
    {
        return '';
    }
}
