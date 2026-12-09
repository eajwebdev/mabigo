<?php

namespace App\Http\Middleware;

use App\Support\AppDownloads;
use Closure;
use Illuminate\Http\Request;
use Symfony\Component\HttpFoundation\Response;

/**
 * Refuses API calls from an app older than the newest *required* release (Admin > App Updates),
 * so an outdated app cannot keep booking or driving even if its own update check was skipped.
 *
 * The apps send X-MabiGo-App (passenger | driver) and X-MabiGo-Version-Code. Requests without
 * them (browsers, tools, old test builds) pass. /config and /health always pass, so an outdated
 * app can still learn where to download the update.
 */
class EnsureAppVersion
{
    public const HEADER_APP = 'X-MabiGo-App';

    public const HEADER_CODE = 'X-MabiGo-Version-Code';

    public function handle(Request $request, Closure $next): Response
    {
        $app = (string) $request->header(self::HEADER_APP);
        $code = $request->header(self::HEADER_CODE);

        if (! isset(AppDownloads::APPS[$app]) || ! is_numeric($code) || $request->is('api/v1/config', 'api/v1/health*')) {
            return $next($request);
        }

        $min = AppDownloads::minRequiredCode($app);
        if ((int) $code >= $min) {
            return $next($request);
        }

        $info = AppDownloads::updateInfo($app);

        return response()->json([
            'message' => 'Please update '.AppDownloads::APPS[$app]['name'].' to keep using it.',
            'errors' => (object) [],
            'code' => 'UPDATE_REQUIRED',
            'latest_version_name' => $info['latest_version_name'] ?? null,
            'download_url' => $info['download_url'] ?? null,
        ], 426);
    }
}
