<?php

use App\Support\Geo\BoundingBox;
use App\Support\Geo\Point;

it('round-trips through the MySQL internal format (lng stored first)', function () {
    $p = Point::make(9.75, 123.0);
    $bin = $p->toMysqlBinary();

    expect(strtoupper(bin2hex($bin)))->toBe('E610000001010000000000000000C05E400000000000802340')
        ->and(Point::fromMysqlBinary($bin)->toArray())->toBe(['lat' => 9.75, 'lng' => 123.0]);
});

afterEach(fn () => Point::setWktLatFirst(null));

it('writes WKT in latitude-longitude order for SRID 4326 on MySQL 8', function () {
    Point::setWktLatFirst(true);
    expect(Point::make(9.75, 123.0)->toWkt())->toBe('POINT(9.7500000 123.0000000)');
});

it('writes WKT in longitude-latitude order on MariaDB (shared hosting)', function () {
    Point::setWktLatFirst(false);
    expect(Point::make(9.75, 123.0)->toWkt())->toBe('POINT(123.0000000 9.7500000)')
        ->and(BoundingBox::around(Point::make(9.734, 122.926), 3)->toWkt())->toStartWith('POLYGON((122.8986570 9.7070507');
});

it('rejects invalid coordinates', function () {
    Point::make(123.0, 9.75);
})->throws(InvalidArgumentException::class);

it('measures distance like ST_Distance_Sphere', function () {
    // 0.01 degree of latitude ~ 1.112 km
    expect(Point::make(9.734, 122.926)->distanceTo(Point::make(9.744, 122.926)))->toEqualWithDelta(1112, 2);
});

it('rounds positions to about 100 m for privacy', function () {
    expect(Point::make(9.734567, 122.926789)->rounded()->toArray())->toBe(['lat' => 9.735, 'lng' => 122.927]);
});

it('builds a bounding box that contains the circle', function () {
    Point::setWktLatFirst(true);
    $c = Point::make(9.734, 122.926);
    $box = BoundingBox::around($c, 3);

    expect($box->contains(Point::make(9.734 + 0.026, 122.926)))->toBeTrue()
        ->and($box->contains(Point::make(9.734 + 0.03, 122.926)))->toBeFalse()
        ->and($box->toWkt())->toStartWith('POLYGON((9.7');
});
