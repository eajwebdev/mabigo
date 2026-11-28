<?php

namespace App\Support;

use Illuminate\Support\Facades\URL;

/**
 * Short-lived signed URL for a file on the private `documents` disk.
 * Only works for a signed-in admin (see routes/web.php).
 */
class DocumentUrl
{
    public static function temporary(string $path, ?int $minutes = null): string
    {
        return URL::temporarySignedRoute(
            'admin.documents.show',
            now()->addMinutes($minutes ?? config('mabigo.document_url_ttl_minutes')),
            ['path' => $path],
        );
    }
}
