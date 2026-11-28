<?php

namespace App\Models;

use App\Enums\OfferResponse;
use Illuminate\Database\Eloquent\Model;
use Illuminate\Database\Eloquent\Relations\BelongsTo;

class RideOffer extends Model
{
    public $timestamps = false;

    protected $fillable = ['ride_id', 'driver_id', 'distance_km', 'sent_at', 'response', 'responded_at'];

    protected function casts(): array
    {
        return [
            'response' => OfferResponse::class,
            'distance_km' => 'float',
            'sent_at' => 'datetime',
            'responded_at' => 'datetime',
        ];
    }

    public function ride(): BelongsTo
    {
        return $this->belongsTo(Ride::class);
    }

    public function driver(): BelongsTo
    {
        return $this->belongsTo(Driver::class);
    }
}
