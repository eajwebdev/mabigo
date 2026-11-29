<?php

namespace App\Services;

use App\Jobs\SendPush;
use App\Jobs\SendSms;
use App\Models\Driver;
use App\Models\Guest;

/** Small helper so business code can say "tell the driver" without plumbing. */
class Notify
{
    public static function sms(?string $phone, string $message): void
    {
        if (filled($phone)) {
            SendSms::dispatch($phone, $message);
        }
    }

    /** @param array<string, scalar|null> $data */
    public static function pushToDriver(Driver $driver, string $event, array $data = [], ?string $title = null, ?string $body = null): void
    {
        $token = $driver->user?->fcm_token;

        if (filled($token)) {
            SendPush::dispatch($token, self::stringify(['event' => $event] + $data), $title, $body);
        }
    }

    /** @param array<string, scalar|null> $data */
    public static function pushToGuest(Guest $guest, string $event, array $data = [], ?string $title = null, ?string $body = null): void
    {
        if (filled($guest->fcm_token)) {
            SendPush::dispatch($guest->fcm_token, self::stringify(['event' => $event] + $data), $title, $body);
        }
    }

    /**
     * @param  array<string, scalar|null>  $data
     * @return array<string, string>
     */
    private static function stringify(array $data): array
    {
        return array_map(fn ($v) => is_bool($v) ? ($v ? 'true' : 'false') : (string) $v, $data);
    }
}
