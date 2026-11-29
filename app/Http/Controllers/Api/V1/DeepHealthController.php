<?php

namespace App\Http\Controllers\Api\V1;

use App\Http\Controllers\Controller;
use App\Support\Heartbeat;
use Illuminate\Http\JsonResponse;

/** For the uptime monitor: 503 when the database, scheduler or queue has stopped. */
class DeepHealthController extends Controller
{
    public function __invoke(): JsonResponse
    {
        $checks = Heartbeat::checks();
        $ok = ! in_array(false, $checks, true);

        return response()->json([
            'status' => $ok ? 'ok' : 'failing',
            'time' => now()->toIso8601String(),
            'checks' => $checks,
        ], $ok ? 200 : 503);
    }
}
