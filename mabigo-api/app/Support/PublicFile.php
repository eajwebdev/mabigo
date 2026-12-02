<?php

namespace App\Support;

use Illuminate\Support\Facades\Storage;

class PublicFile
{
    /**
     * Address of a file on the public disk. During a request it uses the address the phone called
     * (emulator 10.0.2.2, the PC's LAN IP or the real domain); in queued jobs it uses APP_URL.
     */
    public static function url(?string $path): ?string
    {
        if (blank($path)) {
            return null;
        }

        $url = Storage::disk('public')->url($path);

        return app()->runningInConsole() && ! app()->runningUnitTests()
            ? $url
            : url((string) parse_url($url, PHP_URL_PATH));
    }
}
