<?php

// Generates docs/api/MabiGo-API.postman_collection.json
// Usage (from mabigo-api/): php docs/api/build-collection.php

$out = $argv[1] ?? __DIR__.'/MabiGo-API.postman_collection.json';

function req(string $name, string $method, string $path, ?string $auth = null, ?array $json = null, array $opts = []): array
{
    $r = [
        'name' => $name,
        'request' => [
            'method' => $method,
            'header' => [['key' => 'Accept', 'value' => 'application/json']],
            'url' => [
                'raw' => '{{base_url}}'.$path,
                'host' => ['{{base_url}}'],
                'path' => array_values(array_filter(explode('/', explode('?', $path)[0]))),
            ],
        ],
    ];
    if (str_contains($path, '?')) {
        parse_str(explode('?', $path, 2)[1], $q);
        $r['request']['url']['query'] = array_map(fn ($k, $v) => ['key' => $k, 'value' => $v], array_keys($q), $q);
    }
    if ($auth) {
        $r['request']['auth'] = ['type' => 'bearer', 'bearer' => [['key' => 'token', 'value' => '{{'.$auth.'}}', 'type' => 'string']]];
    } else {
        $r['request']['auth'] = ['type' => 'noauth'];
    }
    if ($json !== null) {
        $r['request']['header'][] = ['key' => 'Content-Type', 'value' => 'application/json'];
        $r['request']['body'] = ['mode' => 'raw', 'raw' => json_encode($json, JSON_PRETTY_PRINT | JSON_UNESCAPED_SLASHES), 'options' => ['raw' => ['language' => 'json']]];
    }
    if (isset($opts['form'])) {
        $r['request']['body'] = ['mode' => 'formdata', 'formdata' => $opts['form']];
    }
    if (isset($opts['save'])) {
        [$var, $jsonPath] = $opts['save'];
        $r['event'] = [[
            'listen' => 'test',
            'script' => ['type' => 'text/javascript', 'exec' => [
                'const body = pm.response.json();',
                "const value = body.{$jsonPath};",
                "if (value) { pm.collectionVariables.set('{$var}', value); }",
            ]],
        ]];
    }
    if (isset($opts['description'])) {
        $r['request']['description'] = $opts['description'];
    }

    return $r;
}

$collection = [
    'info' => [
        'name' => 'MabiGo API v1',
        'description' => "MabiGo habal-habal & pedicab booking API (Municipality of Mabinay). Developed by EAJ Web Development Services: https://www.facebook.com/eajwebdev\n\nErrors are always JSON: { \"message\": \"...\", \"errors\": { field: [..] }, \"code\": \"SNAKE_CASE_CODE\" }.\n\nSet `base_url` (local: http://localhost:8000/api/v1). Run 'Guest session' or 'Driver OTP verify' first; they store the token.",
        'schema' => 'https://schema.getpostman.com/json/collection/v2.1.0/collection.json',
    ],
    'variable' => [
        ['key' => 'base_url', 'value' => 'http://localhost:8000/api/v1'],
        ['key' => 'guest_token', 'value' => ''],
        ['key' => 'driver_token', 'value' => ''],
        ['key' => 'driver_phone', 'value' => '09171234567'],
        ['key' => 'otp_code', 'value' => '000000'],
        ['key' => 'device_uuid', 'value' => '0b9f3c7e-2d4a-4b8e-9a51-6c1f0e2d3a4b'],
        ['key' => 'ride_id', 'value' => ''],
    ],
    'item' => [
        ['name' => 'System', 'item' => [
            req('Health', 'GET', '/health'),
        ]],
        ['name' => 'Guest (passenger)', 'item' => [
            req('Guest session', 'POST', '/guest/session', null, ['device_uuid' => '{{device_uuid}}', 'name' => 'Juan Dela Cruz', 'phone' => '0917 123 4567'], [
                'save' => ['guest_token', 'token'],
                'description' => 'No registration. Creates/updates the guest for this device and returns a Sanctum token (ability: guest). Errors: BLOCKED (403), OTP_REQUIRED (403, only when require_passenger_otp is on; resend with otp_code).',
            ]),
            req('Guest OTP request (only if require_passenger_otp)', 'POST', '/guest/otp/request', null, ['phone' => '0917 123 4567']),
            req('Guest me', 'GET', '/guest/me', 'guest_token'),
            req('Guest update profile', 'PUT', '/guest/profile', 'guest_token', ['name' => 'Juan D.', 'phone' => '0917 123 4567']),
            req('Guest FCM token', 'PUT', '/guest/fcm-token', 'guest_token', ['token' => 'fcm-registration-token']),
        ]],
        ['name' => 'Driver: login', 'item' => [
            req('Driver OTP request', 'POST', '/driver/otp/request', null, ['phone' => '{{driver_phone}}'], [
                'save' => ['otp_code', 'debug_code'],
                'description' => '6-digit SMS code, valid 5 min, max 3 requests / 10 min (OTP_RATE_LIMITED). In local debug with SMS_DRIVER=log the response includes debug_code.',
            ]),
            req('Driver OTP verify', 'POST', '/driver/otp/verify', null, ['phone' => '{{driver_phone}}', 'code' => '{{otp_code}}', 'device_name' => 'Postman'], [
                'save' => ['driver_token', 'token'],
                'description' => 'Creates the driver user + draft driver on first login. Errors: OTP_INVALID, OTP_EXPIRED, OTP_TOO_MANY_ATTEMPTS (422), ACCOUNT_DISABLED (403).',
            ]),
            req('Driver logout', 'POST', '/driver/logout', 'driver_token'),
        ]],
        ['name' => 'Driver: registration', 'item' => [
            req('Driver me', 'GET', '/driver/me', 'driver_token', null, ['description' => 'Status, per-document status + reject reasons, missing documents.']),
            req('Driver profile (any subset of fields)', 'POST', '/driver/profile', 'driver_token', [
                'full_name' => 'Pedro Santos',
                'birthdate' => '1990-05-17',
                'barangay_id' => 1,
                'address' => 'Purok 3, Poblacion',
                'emergency_contact_name' => 'Ana Santos',
                'emergency_contact_phone' => '0918 123 4567',
                'vehicle_type' => 'habal_habal',
                'plate_no' => '123ABC',
                'body_no' => null,
                'vehicle_make' => 'Honda TMX',
                'vehicle_color' => 'Red',
                'license_no' => 'G01-23-456789',
                'license_expires_at' => '2028-05-17',
                'license_restriction_codes' => 'A, A1',
                'lgu_permit_no' => null,
                'consent_tracking' => true,
                'consent_privacy' => true,
            ], ['description' => 'Partial updates allowed (resumable wizard). Must be 18+, license must not be expired. Editing license/plate/vehicle type after approval sends the driver back to pending.']),
            ...array_map(fn ($type) => req("Driver upload document: {$type}", 'POST', '/driver/documents', 'driver_token', null, [
                'form' => [
                    ['key' => 'type', 'value' => $type, 'type' => 'text'],
                    ['key' => 'file', 'type' => 'file', 'src' => []],
                ],
                'description' => 'Multipart. JPG/PNG/HEIC up to 8 MB; stored privately as JPG max 1600 px with metadata removed.',
            ]), ['license_front', 'license_back', 'selfie_with_license', 'vehicle_photo', 'or_cr', 'lgu_permit', 'profile_photo']),
            req('Driver submit for approval', 'POST', '/driver/submit', 'driver_token', null, ['description' => 'Errors: PROFILE_INCOMPLETE (422, errors list each missing field/document), ALREADY_SUBMITTED / ALREADY_APPROVED (409).']),
            req('Driver FCM token', 'PUT', '/driver/fcm-token', 'driver_token', ['token' => 'fcm-registration-token']),
        ]],
        ['name' => 'Driver: availability', 'item' => [
            req('Driver go online', 'POST', '/driver/online', 'driver_token', ['lat' => 9.734, 'lng' => 122.926, 'accuracy' => 8], ['description' => 'Approved drivers only. Errors: NOT_APPROVED, SUSPENDED, LICENSE_EXPIRED (403).']),
            req('Driver go offline', 'POST', '/driver/offline', 'driver_token'),
            req('Driver location batch', 'POST', '/driver/location', 'driver_token', [
                'sent_at' => '2026-11-28T09:00:05.000+08:00',
                'points' => [
                    ['lat' => 9.7341, 'lng' => 122.9261, 'accuracy' => 8, 'speed' => 4.2, 'bearing' => 90, 'recorded_at' => '2026-11-28T09:00:00.000+08:00'],
                    ['lat' => 9.7342, 'lng' => 122.9264, 'accuracy' => 7, 'speed' => 4.5, 'bearing' => 92, 'recorded_at' => '2026-11-28T09:00:04.000+08:00'],
                ],
            ], ['description' => 'Up to 100 points (offline queue flush). recorded_at: ISO 8601 or epoch ms. Points with accuracy > 100 m, older than 24 h or implying > 150 km/h are dropped; duplicates ignored. Response tells the app the tracking interval to use.']),
            req('Driver current offer (fallback)', 'GET', '/driver/offers/current', 'driver_token'),
            req('Driver active ride', 'GET', '/driver/rides/active', 'driver_token'),
            req('Driver trip history', 'GET', '/driver/rides', 'driver_token'),
            req('Driver stats (home screen)', 'GET', '/driver/stats', 'driver_token'),
        ]],
        ['name' => 'Lookups', 'item' => [
            req('App config (limits, hotline)', 'GET', '/config'),
            req('Barangays', 'GET', '/barangays', 'guest_token'),
            req('Places', 'GET', '/places', 'guest_token'),
            req('Fare estimate', 'GET', '/fare/estimate?type=habal_habal&from=9.734,122.926&to=9.75,122.94', 'guest_token'),
            req('Nearby drivers (rounded ~100 m)', 'GET', '/drivers/nearby?lat=9.734&lng=122.926&type=habal_habal', 'guest_token'),
        ]],
        ['name' => 'Rides: passenger', 'item' => [
            req('Book a ride', 'POST', '/rides', 'guest_token', [
                'vehicle_type' => 'habal_habal',
                'pickup_lat' => 9.734, 'pickup_lng' => 122.926,
                'pickup_address' => 'Poblacion, Mabinay', 'pickup_details' => 'Near the blue gate',
                'dropoff_lat' => 9.75, 'dropoff_lng' => 122.94, 'dropoff_place_id' => null, 'dropoff_barangay_id' => null,
                'dropoff_details' => 'School gate', 'passenger_count' => 1, 'note' => 'May dala ko nga bag',
            ], [
                'save' => ['ride_id', 'data.id'],
                'description' => 'Drop-off: lat/lng, or dropoff_place_id, or dropoff_barangay_id. Errors: ACTIVE_RIDE_EXISTS (409), TOO_MANY_PASSENGERS / OUTSIDE_SERVICE_AREA (422), TOO_MANY_BOOKINGS (429, 5 per 10 min per device).',
            ]),
            req('My active ride (restore after app restart)', 'GET', '/rides/active', 'guest_token'),
            req('My rides (history)', 'GET', '/rides', 'guest_token'),
            req('Ride details (polling fallback)', 'GET', '/rides/{{ride_id}}', 'guest_token'),
            req('Cancel ride', 'POST', '/rides/{{ride_id}}/cancel', 'guest_token', ['reason' => 'Changed my mind']),
            req('Rate driver', 'POST', '/rides/{{ride_id}}/rate', 'guest_token', ['score' => 5, 'comment' => 'Salamat!']),
            req('SOS (passenger)', 'POST', '/rides/{{ride_id}}/sos', 'guest_token', ['lat' => 9.735, 'lng' => 122.927]),
            req('Report driver', 'POST', '/rides/{{ride_id}}/report', 'guest_token', ['type' => 'rude', 'details' => '...']),
        ]],
        ['name' => 'Rides: driver', 'item' => [
            req('Accept (atomic)', 'POST', '/rides/{{ride_id}}/accept', 'driver_token', null, ['description' => 'First driver wins. Others get 409 ALREADY_TAKEN. Also OFFER_EXPIRED / NOT_OFFERED / DRIVER_BUSY.']),
            req('Decline', 'POST', '/rides/{{ride_id}}/decline', 'driver_token'),
            req('Arrived', 'POST', '/rides/{{ride_id}}/arrived', 'driver_token'),
            req('Start trip', 'POST', '/rides/{{ride_id}}/start', 'driver_token'),
            req('Complete', 'POST', '/rides/{{ride_id}}/complete', 'driver_token'),
            req('No-show (5 min after arrived)', 'POST', '/rides/{{ride_id}}/no-show', 'driver_token'),
            req('Ride details', 'GET', '/rides/{{ride_id}}', 'driver_token'),
            req('Cancel (reason required)', 'POST', '/rides/{{ride_id}}/cancel', 'driver_token', ['reason' => 'Flat tire']),
            req('SOS (driver)', 'POST', '/rides/{{ride_id}}/sos', 'driver_token', ['lat' => 9.735, 'lng' => 122.927]),
        ]],
        ['name' => 'Realtime', 'item' => [
            req('Private channel auth (Pusher protocol)', 'POST', '/broadcasting/auth', 'guest_token', ['socket_id' => '1234.5678', 'channel_name' => 'private-ride.{{ride_id}}'], [
                'description' => 'Channels: private-ride.{id} (passenger + assigned driver), private-driver.{id} (that driver), private-admin (admins, web session). Events: RideOffered, RideTaken, RideOfferClosed, RideStatusChanged, DriverLocationUpdated, DriverStatusChanged, DriverWentOffline, SosRaised.',
            ]),
        ]],
    ],
];

if (getenv('MABIGO_POSTMAN_EXTRA')) {
    $extra = require getenv('MABIGO_POSTMAN_EXTRA');
    $collection['item'] = array_merge($collection['item'], $extra);
}

@mkdir(dirname($out), 0777, true);
file_put_contents($out, json_encode($collection, JSON_PRETTY_PRINT | JSON_UNESCAPED_SLASHES)."\n");
echo "written {$out}\n";
