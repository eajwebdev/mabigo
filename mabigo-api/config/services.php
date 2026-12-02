<?php

return [

    /*
    |--------------------------------------------------------------------------
    | Third Party Services
    |--------------------------------------------------------------------------
    |
    | This file is for storing the credentials for third party services such
    | as Mailgun, Postmark, AWS and more. This file provides the de facto
    | location for this type of information, allowing packages to have
    | a conventional file to locate the various service credentials.
    |
    */

    'postmark' => [
        'token' => env('POSTMARK_TOKEN'),
    ],

    'ses' => [
        'key' => env('AWS_ACCESS_KEY_ID'),
        'secret' => env('AWS_SECRET_ACCESS_KEY'),
        'region' => env('AWS_DEFAULT_REGION', 'us-east-1'),
    ],

    'resend' => [
        'key' => env('RESEND_KEY'),
    ],

    'slack' => [
        'notifications' => [
            'bot_user_oauth_token' => env('SLACK_BOT_USER_OAUTH_TOKEN'),
            'channel' => env('SLACK_BOT_USER_DEFAULT_CHANNEL'),
        ],
    ],

    // SMS for driver OTP, approval notices and SOS. `log` writes messages
    // to the Laravel log instead of sending (local development).
    'sms' => [
        'driver' => env('SMS_DRIVER', 'log'),
        'api_key' => env('SMS_API_KEY'),
        'sender_name' => env('SMS_SENDER_NAME', 'MABIGO'),
    ],

    // Sign in with Google (both apps). The OAuth "Web application" client id; empty = button hidden.
    'google' => [
        'client_id' => env('GOOGLE_CLIENT_ID'),
    ],

    // Admin panel Live Map (Android keys live in local.properties).
    'google_maps' => [
        'js_key' => env('GOOGLE_MAPS_JS_KEY'),
    ],

];
