<?php

namespace App\Support\Geo;

use Illuminate\Database\MySqlConnection;
use Illuminate\Support\Facades\DB;
use InvalidArgumentException;
use JsonSerializable;

/**
 * A WGS84 (SRID 4326) coordinate.
 *
 * MySQL 8 and MariaDB (shared hosting) notes:
 *  - The internal storage format is the same: [4-byte SRID][WKB] with X = longitude, Y = latitude.
 *  - WKT differs: MySQL 8 reads SRID 4326 WKT as "POINT(lat lng)" (EPSG axis order), MariaDB
 *    always reads "POINT(x y)" = "POINT(lng lat)". Use toWkt(), which follows the server.
 */
final class Point implements JsonSerializable
{
    public const SRID = 4326;

    private static ?bool $wktLatFirst = null;

    /** True on MySQL 8 (WKT "lat lng"), false on MariaDB (WKT "lng lat"). Detected once. */
    public static function wktLatFirst(): bool
    {
        if (self::$wktLatFirst === null) {
            $connection = DB::connection();
            self::$wktLatFirst = ! ($connection instanceof MySqlConnection && $connection->isMaria());
        }

        return self::$wktLatFirst;
    }

    /** Tests: force an axis order, or null to detect from the database again. */
    public static function setWktLatFirst(?bool $latFirst): void
    {
        self::$wktLatFirst = $latFirst;
    }

    /** One "a b" WKT coordinate pair in the server's axis order. */
    public static function wktPair(float $lat, float $lng): string
    {
        return self::wktLatFirst() ? sprintf('%.7F %.7F', $lat, $lng) : sprintf('%.7F %.7F', $lng, $lat);
    }

    public function __construct(
        public readonly float $lat,
        public readonly float $lng,
    ) {
        if ($lat < -90 || $lat > 90 || $lng < -180 || $lng > 180) {
            throw new InvalidArgumentException("Invalid coordinate ({$lat}, {$lng}).");
        }
    }

    public static function make(float|string $lat, float|string $lng): self
    {
        return new self((float) $lat, (float) $lng);
    }

    /** The "no fix yet" placeholder used for drivers.location. */
    public static function zero(): self
    {
        return new self(0.0, 0.0);
    }

    public function isZero(): bool
    {
        return $this->lat == 0.0 && $this->lng == 0.0;
    }

    /** Decode MySQL's internal geometry value (SRID + WKB). */
    public static function fromMysqlBinary(string $value): self
    {
        if (strlen($value) !== 25) {
            throw new InvalidArgumentException('Not a MySQL POINT value.');
        }

        $header = unpack('Vsrid/Corder/Vtype', substr($value, 0, 9));

        if ($header['type'] !== 1) {
            throw new InvalidArgumentException('Geometry is not a POINT.');
        }

        $format = $header['order'] === 1 ? 'e' : 'E';
        $x = unpack($format, substr($value, 9, 8))[1];
        $y = unpack($format, substr($value, 17, 8))[1];

        return new self($y, $x);
    }

    /** Encode as MySQL's internal geometry value (SRID + little-endian WKB). */
    public function toMysqlBinary(): string
    {
        return pack('VCV', self::SRID, 1, 1).pack('e', $this->lng).pack('e', $this->lat);
    }

    /** WKT for ST_GeomFromText(?, 4326), in the database server's axis order. */
    public function toWkt(): string
    {
        return 'POINT('.self::wktPair($this->lat, $this->lng).')';
    }

    /** Great-circle distance in meters (same model as ST_Distance_Sphere). */
    public function distanceTo(self $other): float
    {
        $r = 6370986.0; // ST_Distance_Sphere default radius
        $dLat = deg2rad($other->lat - $this->lat);
        $dLng = deg2rad($other->lng - $this->lng);
        $a = sin($dLat / 2) ** 2 + cos(deg2rad($this->lat)) * cos(deg2rad($other->lat)) * sin($dLng / 2) ** 2;

        return 2 * $r * asin(min(1.0, sqrt($a)));
    }

    /** Round to ~100 m for privacy (3 decimals ≈ 111 m latitude). */
    public function rounded(int $decimals = 3): self
    {
        return new self(round($this->lat, $decimals), round($this->lng, $decimals));
    }

    /** @return array{lat: float, lng: float} */
    public function toArray(): array
    {
        return ['lat' => $this->lat, 'lng' => $this->lng];
    }

    /** @return array{lat: float, lng: float} */
    public function jsonSerialize(): array
    {
        return $this->toArray();
    }
}
