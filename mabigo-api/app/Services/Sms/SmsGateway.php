<?php

namespace App\Services\Sms;

use App\Support\Settings;

/**
 * Which SMS provider MabiGo uses. Chosen in Admin > Settings > SMS; the .env values
 * (SMS_DRIVER, SMS_API_KEY, SMS_SENDER_NAME) are only the starting values.
 */
class SmsGateway
{
    /** provider key => label shown in the admin */
    public const PROVIDERS = [
        'semaphore' => 'Semaphore (semaphore.co)',
        'unisms' => 'UniSMS (unismsapi.com)',
        'log' => 'Not set: no SMS (codes only in the server log)',
    ];

    public static function provider(): string
    {
        $provider = Settings::string('sms_provider');

        return array_key_exists($provider, self::PROVIDERS) ? $provider : 'log';
    }

    public static function apiKey(): string
    {
        return Settings::secret('sms_api_key', (string) config('services.sms.api_key'));
    }

    public static function senderName(): string
    {
        return trim(Settings::string('sms_sender_name'));
    }

    /** A real provider with a key is set: SMS really reach phones. */
    public static function isConfigured(): bool
    {
        return self::provider() !== 'log' && self::apiKey() !== '';
    }

    /**
     * Login codes can reach the user: a real provider, or a developer PC where the code is
     * shown in the log / debug build. When false, drivers sign in with Google instead.
     */
    public static function canDeliverCodes(): bool
    {
        return self::isConfigured() || ! app()->isProduction();
    }

    /** Passenger SMS check is on in the admin AND codes can be delivered. */
    public static function passengerOtpRequired(): bool
    {
        return Settings::bool('require_passenger_otp') && self::canDeliverCodes();
    }

    public static function sender(): SmsSender
    {
        return match (self::provider()) {
            'semaphore' => new SemaphoreSmsSender(self::apiKey(), self::senderName()),
            'unisms' => new UniSmsSender(self::apiKey(), self::senderName()),
            default => new LogSmsSender,
        };
    }
}
