<?php

namespace App\Models;

use Illuminate\Database\Eloquent\Builder;
use Illuminate\Database\Eloquent\Model;
use Illuminate\Database\Eloquent\Relations\BelongsTo;

class AppRelease extends Model
{
    protected $fillable = [
        'app', 'version_code', 'version_name', 'path', 'filename', 'size', 'sha256',
        'notes', 'is_required', 'uploaded_by', 'withdrawn_at',
    ];

    protected function casts(): array
    {
        return [
            'version_code' => 'integer',
            'size' => 'integer',
            'is_required' => 'boolean',
            'withdrawn_at' => 'datetime',
            'download_count' => 'integer',
        ];
    }

    public function uploader(): BelongsTo
    {
        return $this->belongsTo(User::class, 'uploaded_by');
    }

    /** @param Builder<self> $query */
    public function scopeLive(Builder $query): void
    {
        $query->whereNull('withdrawn_at');
    }

    public function isWithdrawn(): bool
    {
        return $this->withdrawn_at !== null;
    }
}
