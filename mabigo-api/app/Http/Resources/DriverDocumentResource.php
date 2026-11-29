<?php

namespace App\Http\Resources;

use App\Models\DriverDocument;
use Illuminate\Http\Request;
use Illuminate\Http\Resources\Json\JsonResource;

/** For the driver's own app. Never includes the file path or a URL. @mixin DriverDocument */
class DriverDocumentResource extends JsonResource
{
    public function toArray(Request $request): array
    {
        return [
            'type' => $this->type->value,
            'label' => $this->type->label(),
            'status' => $this->status->value,
            'reject_reason' => $this->reject_reason,
            'uploaded_at' => $this->updated_at?->toIso8601String(),
            'reviewed_at' => $this->reviewed_at?->toIso8601String(),
        ];
    }
}
