<?php

namespace App\Http\Controllers\Api\V1;

use App\Http\Controllers\Controller;
use App\Models\Driver;
use App\Support\Geo\Point;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;

/** Go online / offline. Online requires an approved driver (`driver.approved`). */
class DriverAvailabilityController extends Controller
{
    /** POST /driver/online { lat?, lng?, accuracy? } */
    public function online(Request $request): JsonResponse
    {
        $data = $request->validate([
            'lat' => ['nullable', 'numeric', 'between:-90,90', 'required_with:lng'],
            'lng' => ['nullable', 'numeric', 'between:-180,180', 'required_with:lat'],
            'accuracy' => ['nullable', 'numeric', 'min:0'],
        ]);

        /** @var Driver $driver */
        $driver = $request->user()->driver;
        $driver->is_online = true;

        if (isset($data['lat'], $data['lng'])) {
            $driver->location = Point::make($data['lat'], $data['lng']);
            $driver->location_at = now();
            $driver->location_accuracy = $data['accuracy'] ?? null;
        }

        $driver->save();

        return response()->json(['is_online' => true, 'on_ride' => $driver->on_ride]);
    }

    /** POST /driver/offline */
    public function offline(Request $request): JsonResponse
    {
        /** @var Driver $driver */
        $driver = $request->user()->driver;
        $driver->forceFill(['is_online' => false])->save();

        return response()->json(['is_online' => false, 'on_ride' => $driver->on_ride]);
    }
}
