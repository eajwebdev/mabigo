<?php

namespace App\Models;

use App\Enums\DocumentStatus;
use App\Enums\DocumentType;
use App\Support\DocumentUrl;
use Database\Factories\DriverDocumentFactory;
use Illuminate\Database\Eloquent\Factories\HasFactory;
use Illuminate\Database\Eloquent\Model;
use Illuminate\Database\Eloquent\Relations\BelongsTo;

/**
 * @property DocumentType $type
 * @property DocumentStatus $status
 */
class DriverDocument extends Model
{
    /** @use HasFactory<DriverDocumentFactory> */
    use HasFactory;

    protected $fillable = ['driver_id', 'type', 'path', 'status', 'reject_reason', 'reviewed_by', 'reviewed_at'];

    protected $hidden = ['path'];

    protected function casts(): array
    {
        return [
            'type' => DocumentType::class,
            'status' => DocumentStatus::class,
            'reviewed_at' => 'datetime',
        ];
    }

    public function driver(): BelongsTo
    {
        return $this->belongsTo(Driver::class);
    }

    public function reviewer(): BelongsTo
    {
        return $this->belongsTo(User::class, 'reviewed_by');
    }

    /** Short-lived signed URL for admins (never a public URL). */
    public function signedUrl(?int $minutes = null): string
    {
        return DocumentUrl::temporary($this->path, $minutes);
    }
}
