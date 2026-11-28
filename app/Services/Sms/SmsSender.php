<?php

namespace App\Services\Sms;

/** Sends a text message to a +639XXXXXXXXX number. */
interface SmsSender
{
    public function send(string $phone, string $message): void;
}
