<?php

namespace App\Models;

use App\Enums\Party;
use App\Enums\ReportStatus;
use App\Enums\ReportType;
use Illuminate\Database\Eloquent\Model;
use Illuminate\Database\Eloquent\Relations\BelongsTo;

class Report extends Model
{
    protected $fillable = ['ride_id', 'reporter', 'type', 'details', 'status', 'handled_by'];

    protected function casts(): array
    {
        return [
            'reporter' => Party::class,
            'type' => ReportType::class,
            'status' => ReportStatus::class,
        ];
    }

    public function ride(): BelongsTo
    {
        return $this->belongsTo(Ride::class);
    }

    public function handler(): BelongsTo
    {
        return $this->belongsTo(User::class, 'handled_by');
    }
}
