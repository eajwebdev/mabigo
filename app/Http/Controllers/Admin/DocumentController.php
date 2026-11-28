<?php

namespace App\Http\Controllers\Admin;

use App\Http\Controllers\Controller;
use Illuminate\Support\Facades\Storage;
use Symfony\Component\HttpFoundation\StreamedResponse;

/**
 * Streams a private driver document (license, selfie, OR/CR) to a signed-in
 * admin. The route requires a valid signature and an authenticated user;
 * the admin-role check is added with the admin panel in Prompt 04.
 */
class DocumentController extends Controller
{
    public function __invoke(string $path): StreamedResponse
    {
        abort_if($path === '' || str_contains($path, '..') || str_contains($path, "\0"), 404);

        $disk = Storage::disk(config('mabigo.documents_disk'));

        abort_unless($disk->exists($path), 404);

        return $disk->response($path, null, [
            'Cache-Control' => 'private, no-store, max-age=0',
            'X-Content-Type-Options' => 'nosniff',
        ]);
    }
}
