<?php

namespace App\Services\Google;

/** The Google account behind a verified ID token. */
final readonly class GoogleIdentity
{
    public function __construct(
        public string $sub,       // Google's permanent account id
        public string $email,
        public ?string $name = null,
    ) {}
}
