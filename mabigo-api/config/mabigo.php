<?php

/*
|--------------------------------------------------------------------------
| MabiGo defaults
|--------------------------------------------------------------------------
|
| Business defaults from 00-PROJECT-BRIEF.md. Admins will be able to
| override most of these from the `settings` table (Prompt 02/04); this
| file is the fallback when no setting row exists.
|
*/

$serviceArea = array_map('floatval', array_pad(
    explode(',', (string) env('MABIGO_SERVICE_AREA', '9.60,122.85,9.85,123.15')),
    4,
    0
));

return [

    /*
    | EAJ credit (Brief section 7). Every EAJ logo/name links here.
    */
    'eaj_facebook_url' => env('EAJ_FACEBOOK_URL', 'https://www.facebook.com/eajwebdev'),
    'eaj_email' => env('EAJ_EMAIL', 'abriljredwin@gmail.com'),

    /*
    | Vehicle types and the maximum passengers per booking (Brief 3.4).
    */
    'vehicle_types' => ['habal_habal', 'pedicab'],

    'max_passengers' => [
        'habal_habal' => 2,
        'pedicab' => 3,
    ],

    /*
    | Booking dispatch (Brief 3.4, Prompt 05): offer to the nearest N online
    | approved drivers within the search radius; offers time out after 20 s;
    | after 30 s without an accept the radius doubles and the next N are
    | offered; after 3 minutes the ride expires.
    */
    'dispatch' => [
        'search_radius_km' => 3,
        'max_drivers_offered' => 5,
        'offer_timeout_seconds' => 20,
        'escalate_after_seconds' => 30,
        'radius_multiplier' => 2,
        'max_search_radius_km' => 20,
        'ride_expire_minutes' => 3,
        'no_show_wait_minutes' => 5,
        'road_factor' => 1.4,       // straight line x 1.4 ~ road distance
    ],

    /*
    | LGU hotline for SOS (TODO: get the number from the LGU).
    */
    'lgu_hotline' => env('MABIGO_LGU_HOTLINE', 'TODO'),

    'emergency_number' => '911',

    /*
    | Oldest Android the website promises. The apps install on 6.0+, but a free Let's Encrypt
    | certificate (shared hosting) is only trusted from Android 8: set MABIGO_MIN_ANDROID=8.0 there.
    */
    'min_android' => env('MABIGO_MIN_ANDROID', '6.0'),

    /*
    | Data Privacy (RA 10173): shown on the privacy page. The "draft" notice
    | stays until the LGU's Data Protection Officer approves the text.
    */
    'dpo_contact' => 'TODO',
    'legal_approved' => false,

    /*
    | Driver tracking while online (Brief 3.3).
    */
    'tracking' => [
        'idle_interval_seconds' => 15,
        'idle_min_distance_m' => 25,
        'trip_interval_seconds' => 4,
        'trip_min_distance_m' => 10,
    ],

    /*
    | Data retention in days (Brief 3.3, RA 10173 Data Privacy Act).
    */
    'retention_days' => [
        'driver_locations' => 30,
        'ride_locations' => 90,
    ],

    /*
    | Guest (passenger) anti-abuse rules (Brief 3.1).
    */
    'guest' => [
        'max_active_bookings' => 1,
        'booking_attempts' => 5,
        'booking_attempts_window_minutes' => 10,
        'no_show_threshold' => 3,
        'no_show_window_days' => 30,
        'no_show_block_days' => 7,
    ],

    /*
    | Driver license expiry warnings and auto-suspend (Brief 3.2).
    */
    'license' => [
        'warn_days_before' => '30,7',   // comma-separated days before expiry
    ],

    /*
    | LGU feature toggles (default false; LGU can enable later).
    */
    'require_passenger_otp' => false,
    'require_lgu_permit' => false,

    /*
    | Service area bounding box: south, west, north, east.
    | TODO: confirm the real Mabinay boundary with the LGU.
    */
    'service_area' => [
        'south' => $serviceArea[0],
        'west' => $serviceArea[1],
        'north' => $serviceArea[2],
        'east' => $serviceArea[3],
    ],

    /*
    | Private disk for driver documents (license, OR/CR, selfie).
    | Never public; served to admins only through a signed route.
    */
    'documents_disk' => env('FILESYSTEM_DOCUMENTS_DISK', 'documents'),

    'document_url_ttl_minutes' => 10,

    /*
    | First admin account, created by the admin seeder (Prompt 04).
    */
    'admin' => [
        'email' => env('ADMIN_EMAIL'),
        'password' => env('ADMIN_PASSWORD'),
    ],

    /*
    | Shared hosting (no Supervisor): let the cron-run scheduler keep one queue
    | worker alive (restarted every minute). Leave false on a VPS with Supervisor.
    */
    'queue_via_scheduler' => (bool) env('MABIGO_QUEUE_VIA_SCHEDULER', false),

];
