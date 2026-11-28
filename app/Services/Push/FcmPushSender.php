<?php

namespace App\Services\Push;

use Kreait\Firebase\Contract\Messaging;
use Kreait\Firebase\Exception\Messaging\NotFound;
use Kreait\Firebase\Messaging\AndroidConfig;
use Kreait\Firebase\Messaging\CloudMessage;
use Kreait\Firebase\Messaging\Notification;

/** Firebase Cloud Messaging through kreait/laravel-firebase. */
class FcmPushSender implements PushSender
{
    public function __construct(private readonly Messaging $messaging) {}

    public function send(string $token, array $data, ?string $title = null, ?string $body = null): void
    {
        $message = CloudMessage::new()
            ->toToken($token)
            ->withData(array_map('strval', $data))
            ->withAndroidConfig(AndroidConfig::fromArray([
                'priority' => 'high',
                'ttl' => '120s',
            ]));

        if ($title !== null) {
            $message = $message->withNotification(Notification::create($title, $body));
        }

        try {
            $this->messaging->send($message);
        } catch (NotFound) {
            // Token no longer valid (app uninstalled); nothing to do.
        }
    }
}
