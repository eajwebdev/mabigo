<?php

namespace App\Support\Geo;

/** Square box around a point; used as a spatial-index prefilter (MBRContains). */
final class BoundingBox
{
    public function __construct(
        public readonly float $south,
        public readonly float $west,
        public readonly float $north,
        public readonly float $east,
    ) {}

    public static function around(Point $center, float $km): self
    {
        $dLat = $km / 111.32;
        $dLng = $km / (111.32 * max(0.01, cos(deg2rad($center->lat))));

        return new self(
            max(-90, $center->lat - $dLat),
            max(-180, $center->lng - $dLng),
            min(90, $center->lat + $dLat),
            min(180, $center->lng + $dLng),
        );
    }

    public function contains(Point $p): bool
    {
        return $p->lat >= $this->south && $p->lat <= $this->north
            && $p->lng >= $this->west && $p->lng <= $this->east;
    }

    /** Polygon WKT for ST_GeomFromText(?, 4326), in the database server's axis order. */
    public function toWkt(): string
    {
        $f = fn (float $lat, float $lng) => Point::wktPair($lat, $lng);

        return 'POLYGON(('.implode(', ', [
            $f($this->south, $this->west),
            $f($this->south, $this->east),
            $f($this->north, $this->east),
            $f($this->north, $this->west),
            $f($this->south, $this->west),
        ]).'))';
    }
}
