<?php

namespace App\Services\Push;

/**
 * Push to one device (FCM registration token).
 * `$data` values are strings (FCM data message); `$title`/`$body` add a
 * visible notification for when the app is in the background.
 */
interface PushSender
{
    /** @param array<string, string> $data */
    public function send(string $token, array $data, ?string $title = null, ?string $body = null): void;
}
