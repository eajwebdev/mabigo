<?php

namespace App\Http\Resources;

use App\Models\Driver;
use Illuminate\Http\Request;
use Illuminate\Http\Resources\Json\JsonResource;
use Illuminate\Support\Facades\Storage;

/**
 * What a passenger sees about the assigned driver (Brief 3.4):
 * photo, name, plate, vehicle, "LGU Verified" badge, rating, phone.
 *
 * @mixin Driver
 */
class DriverCardResource extends JsonResource
{
    public function toArray(Request $request): array
    {
        return [
            'id' => $this->id,
            'name' => $this->displayName(),
            'photo_url' => $this->photo_path ? Storage::disk('public')->url($this->photo_path) : null,
            'phone' => $this->user?->phone,
            'vehicle_type' => $this->vehicle_type?->value,
            'plate' => $this->vehicleNumber(),
            'vehicle_make' => $this->vehicle_make,
            'vehicle_color' => $this->vehicle_color,
            'rating_avg' => round((float) $this->rating_avg, 2),
            'rating_count' => (int) $this->rating_count,
            'lgu_verified' => $this->approved_at !== null,
        ];
    }
}
