<?php

namespace App\Http\Controllers\Api\V1;

use App\Enums\VehicleType;
use App\Http\Controllers\Controller;
use App\Models\Barangay;
use App\Models\Driver;
use App\Models\Place;
use App\Services\Google\GoogleIdTokenVerifier;
use App\Services\Rides\FareCalculator;
use App\Services\Sms\SmsGateway;
use App\Support\AppDownloads;
use App\Support\Geo\Point;
use App\Support\Settings;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;
use Illuminate\Support\Facades\Cache;
use Illuminate\Validation\Rule;

/** Cached lists, fare estimate, nearby drivers, and app config for both apps. */
class LookupController extends Controller
{
    /** GET /barangays */
    public function barangays(): JsonResponse
    {
        $data = Cache::remember('api.barangays', 600, fn () => Barangay::query()->where('is_active', true)->orderBy('name')->get()
            ->map(fn (Barangay $b) => ['id' => $b->id, 'name' => $b->name] + $b->center->toArray())->values()->all());

        return response()->json(['data' => $data]);
    }

    /** GET /places */
    public function places(): JsonResponse
    {
        $data = Cache::remember('api.places', 600, fn () => Place::query()->with('barangay')->where('is_active', true)->orderBy('name')->get()
            ->map(fn (Place $p) => ['id' => $p->id, 'name' => $p->name, 'barangay_id' => $p->barangay_id, 'barangay' => $p->barangay?->name] + $p->location->toArray())->values()->all());

        return response()->json(['data' => $data]);
    }

    /** GET /config: limits the apps need (passenger stepper max, timeouts, hotline). */
    public function config(): JsonResponse
    {
        return response()->json([
            'max_passengers' => [
                'habal_habal' => Settings::int('max_passengers_habal_habal'),
                'pedicab' => Settings::int('max_passengers_pedicab'),
            ],
            'offer_timeout_seconds' => Settings::int('offer_timeout_seconds'),
            'no_show_wait_minutes' => Settings::int('no_show_wait_minutes'),
            'require_passenger_otp' => SmsGateway::passengerOtpRequired(),
            // false = no SMS provider yet: drivers sign in with Google and type their number.
            'sms_ready' => SmsGateway::canDeliverCodes(),
            'require_lgu_permit' => Settings::bool('require_lgu_permit'),
            'lgu_hotline' => ($h = Settings::string('lgu_hotline')) === 'TODO' ? null : $h,
            'emergency_number' => Settings::string('emergency_number'),
            'service_area' => Settings::serviceArea(),
            'tracking' => Settings::tracking(),
            'eaj_facebook_url' => Settings::string('eaj_facebook_url'),
            'google_client_id' => GoogleIdTokenVerifier::clientId(), // null = hide "Continue with Google"
            // Update check: apps below min_version_code must update before they can be used.
            'app_versions' => collect(AppDownloads::APPS)->map(fn ($meta, $app) => AppDownloads::updateInfo($app))->all(),
            'privacy_url' => url('/privacy'),
            'terms_url' => url('/terms'),
        ]);
    }

    /** GET /fare/estimate?type=habal_habal&from=lat,lng&to=lat,lng */
    public function fareEstimate(Request $request, FareCalculator $fares): JsonResponse
    {
        $data = $request->validate([
            'type' => ['required', Rule::enum(VehicleType::class)],
            'from' => ['required', 'string', 'regex:/^-?\d+(\.\d+)?,-?\d+(\.\d+)?$/'],
            'to' => ['required', 'string', 'regex:/^-?\d+(\.\d+)?,-?\d+(\.\d+)?$/'],
        ]);

        return response()->json($fares->estimate(VehicleType::from($data['type']), $this->point($data['from']), $this->point($data['to'])));
    }

    /** GET /drivers/nearby?lat&lng&type: count + positions rounded to ~100 m (privacy). */
    public function nearbyDrivers(Request $request): JsonResponse
    {
        $data = $request->validate([
            'lat' => ['required', 'numeric', 'between:-90,90'],
            'lng' => ['required', 'numeric', 'between:-180,180'],
            'type' => ['nullable', Rule::enum(VehicleType::class)],
        ]);

        $radius = Settings::float('search_radius_km') * 2;
        $drivers = Driver::query()
            ->available($data['type'] ?? null)
            ->nearest((float) $data['lat'], (float) $data['lng'], $radius)
            ->limit(30)
            ->get();

        return response()->json([
            'count' => $drivers->count(),
            'radius_km' => $radius,
            'drivers' => $drivers->map(fn (Driver $d) => $d->location->rounded()->toArray() + ['vehicle_type' => $d->vehicle_type?->value])->values(),
        ]);
    }

    private function point(string $value): Point
    {
        [$lat, $lng] = array_map('floatval', explode(',', $value));

        return Point::make($lat, $lng);
    }
}
