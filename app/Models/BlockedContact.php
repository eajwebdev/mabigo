<?php

namespace App\Models;

use App\Enums\BlockType;
use Illuminate\Database\Eloquent\Builder;
use Illuminate\Database\Eloquent\Model;
use Illuminate\Database\Eloquent\Relations\BelongsTo;

class BlockedContact extends Model
{
    protected $fillable = ['type', 'value', 'reason', 'blocked_by', 'expires_at'];

    protected function casts(): array
    {
        return [
            'type' => BlockType::class,
            'expires_at' => 'datetime',
        ];
    }

    public function blocker(): BelongsTo
    {
        return $this->belongsTo(User::class, 'blocked_by');
    }

    /** @param Builder<BlockedContact> $query */
    public function scopeActive(Builder $query): void
    {
        $query->where(fn (Builder $q) => $q->whereNull('expires_at')->orWhere('expires_at', '>', now()));
    }

    public static function isBlocked(?string $phone, ?string $deviceUuid): bool
    {
        return static::query()->active()->where(function (Builder $q) use ($phone, $deviceUuid) {
            $q->where(fn (Builder $q) => $q->where('type', BlockType::Phone->value)->where('value', (string) $phone))
                ->orWhere(fn (Builder $q) => $q->where('type', BlockType::Device->value)->where('value', (string) $deviceUuid));
        })->exists();
    }
}
