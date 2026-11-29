<?php

namespace App\Casts;

use App\Support\Geo\Point;
use Illuminate\Contracts\Database\Eloquent\CastsAttributes;
use Illuminate\Database\Eloquent\Model;
use InvalidArgumentException;

/**
 * Casts a MySQL `POINT SRID 4326` column to {@see Point} and back.
 * Accepts a Point or ['lat' => .., 'lng' => ..] when setting.
 *
 * @implements CastsAttributes<Point|null, Point|array|null>
 */
class PointCast implements CastsAttributes
{
    public function get(Model $model, string $key, mixed $value, array $attributes): ?Point
    {
        if ($value === null || $value === '') {
            return null;
        }

        return Point::fromMysqlBinary($value);
    }

    public function set(Model $model, string $key, mixed $value, array $attributes): ?string
    {
        if ($value === null) {
            return null;
        }

        if (is_array($value) && isset($value['lat'], $value['lng'])) {
            $value = Point::make($value['lat'], $value['lng']);
        }

        if (! $value instanceof Point) {
            throw new InvalidArgumentException("The {$key} attribute must be a Point.");
        }

        return $value->toMysqlBinary();
    }
}
