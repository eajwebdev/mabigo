<?php

namespace App\Support;

/** Philippine mobile numbers, normalized to +639XXXXXXXXX. */
final class PhoneNumber
{
    /**
     * Accepts 09XXXXXXXXX, 9XXXXXXXXX, 639XXXXXXXXX, +639XXXXXXXXX
     * with optional spaces, dashes, dots or brackets.
     */
    public static function normalize(?string $input): ?string
    {
        if ($input === null) {
            return null;
        }

        $digits = preg_replace('/[\s\-\.\(\)]/', '', trim($input));

        if (! is_string($digits) || $digits === '') {
            return null;
        }

        $patterns = [
            '/^\+639(\d{9})$/',
            '/^639(\d{9})$/',
            '/^09(\d{9})$/',
            '/^9(\d{9})$/',
        ];

        foreach ($patterns as $pattern) {
            if (preg_match($pattern, $digits, $m)) {
                return '+639'.$m[1];
            }
        }

        return null;
    }

    /** +639171234567 -> 0917 123 4567 (for display). */
    public static function display(?string $e164): ?string
    {
        if ($e164 === null || ! preg_match('/^\+63(9\d{2})(\d{3})(\d{4})$/', $e164, $m)) {
            return $e164;
        }

        return "0{$m[1]} {$m[2]} {$m[3]}";
    }
}
