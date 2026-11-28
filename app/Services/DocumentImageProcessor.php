<?php

namespace App\Services;

use App\Exceptions\ApiException;
use Illuminate\Http\UploadedFile;
use Intervention\Image\Encoders\JpegEncoder;
use Intervention\Image\Interfaces\ImageInterface;
use Intervention\Image\Laravel\Facades\Image;
use Throwable;

/**
 * Normalizes uploaded document photos (Prompt 03): any of JPG/PNG/HEIC ->
 * upright JPG, max 1600 px, all metadata (EXIF incl. GPS location) stripped.
 */
class DocumentImageProcessor
{
    public const MAX_SIDE = 1600;

    public const QUALITY = 80;

    public function toJpeg(UploadedFile $file, int $maxSide = self::MAX_SIDE, int $quality = self::QUALITY): string
    {
        return (string) $this->decode($file)
            ->scaleDown($maxSide, $maxSide)
            ->encode(new JpegEncoder(quality: $quality, strip: true));
    }

    /** Square-ish thumbnail for the public driver photo. */
    public function thumbnail(UploadedFile $file, int $side = 256): string
    {
        return (string) $this->decode($file)
            ->cover($side, $side)
            ->encode(new JpegEncoder(quality: 75, strip: true));
    }

    private function decode(UploadedFile $file): ImageInterface
    {
        try {
            // orient(): apply the EXIF rotation before metadata is stripped.
            return Image::decodePath($file->getRealPath())->orient();
        } catch (Throwable) {
            throw new ApiException(
                'This photo could not be read. Please take the photo again or choose a JPG/PNG.',
                'UNSUPPORTED_IMAGE',
                422,
                ['file' => ['This photo could not be read. Please take the photo again or choose a JPG/PNG.']],
            );
        }
    }
}
