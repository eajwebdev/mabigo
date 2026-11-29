<?php

namespace Database\Seeders;

use Intervention\Image\Encoders\JpegEncoder;
use Intervention\Image\Laravel\Facades\Image;

/** Generates a plain placeholder JPG for demo driver documents. */
final class DemoImage
{
    private const COLORS = ['#cbd5e1', '#e2e8f0', '#f1f5f9', '#fce7f3', '#dbeafe'];

    public static function make(string $label, string $name): string
    {
        $color = self::COLORS[crc32($label) % count(self::COLORS)];

        return (string) Image::createImage(800, 500)
            ->fill($color)
            ->encode(new JpegEncoder(quality: 70));
    }
}
