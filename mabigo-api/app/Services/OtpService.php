<?php

namespace App\Services;

use App\Enums\OtpPurpose;
use App\Exceptions\ApiException;
use App\Models\OtpCode;
use App\Services\Sms\SmsGateway;
use Illuminate\Support\Facades\Hash;
use Illuminate\Support\Facades\RateLimiter;

/**
 * SMS one-time codes (Prompt 03):
 * 6 digits, valid 5 minutes, max 5 attempts, max 3 requests per 10 minutes per phone.
 */
class OtpService
{
    public const TTL_MINUTES = 5;

    public const MAX_ATTEMPTS = 5;

    public const MAX_REQUESTS = 3;

    public const REQUEST_WINDOW_SECONDS = 600;

    /** @return array{expires_in: int, debug_code?: string} */
    public function request(string $phone, OtpPurpose $purpose): array
    {
        $key = 'otp-request:'.$purpose->value.':'.$phone;

        if (RateLimiter::tooManyAttempts($key, self::MAX_REQUESTS)) {
            $seconds = RateLimiter::availableIn($key);

            throw new ApiException(
                "Too many code requests. Try again in {$seconds} seconds.",
                'OTP_RATE_LIMITED',
                429,
                headers: ['Retry-After' => (string) $seconds],
            );
        }

        RateLimiter::hit($key, self::REQUEST_WINDOW_SECONDS);

        // Only the newest code is valid.
        OtpCode::query()->where('phone', $phone)->where('purpose', $purpose->value)
            ->whereNull('used_at')->update(['used_at' => now()]);

        $code = str_pad((string) random_int(0, 999999), 6, '0', STR_PAD_LEFT);

        OtpCode::query()->create([
            'phone' => $phone,
            'purpose' => $purpose,
            'code_hash' => Hash::make($code),
            'attempts' => 0,
            'expires_at' => now()->addMinutes(self::TTL_MINUTES),
        ]);

        Notify::sms($phone, "Your MabiGo code is {$code}. It expires in ".self::TTL_MINUTES.' minutes. Do not share this code with anyone.');

        $result = ['expires_in' => self::TTL_MINUTES * 60];

        // Local development only: the code is echoed so the apps can be tested without SMS.
        if (config('app.debug') && SmsGateway::provider() === 'log' && ! app()->isProduction()) {
            $result['debug_code'] = $code;
        }

        return $result;
    }

    /** Throws ApiException unless the code is correct; marks it used. */
    public function verify(string $phone, string $code, OtpPurpose $purpose): void
    {
        $otp = OtpCode::query()->where('phone', $phone)->where('purpose', $purpose->value)
            ->whereNull('used_at')->latest('id')->first();

        if ($otp === null || $otp->expires_at->isPast()) {
            throw new ApiException('The code has expired. Please request a new one.', 'OTP_EXPIRED', 422, [
                'code' => ['The code has expired. Please request a new one.'],
            ]);
        }

        if ($otp->attempts >= self::MAX_ATTEMPTS) {
            throw new ApiException('Too many wrong attempts. Please request a new code.', 'OTP_TOO_MANY_ATTEMPTS', 422, [
                'code' => ['Too many wrong attempts. Please request a new code.'],
            ]);
        }

        if (! Hash::check($code, $otp->code_hash)) {
            $otp->increment('attempts');
            $left = self::MAX_ATTEMPTS - $otp->attempts;

            throw new ApiException('Wrong code.', 'OTP_INVALID', 422, [
                'code' => [$left > 0 ? "Wrong code. {$left} attempt(s) left." : 'Too many wrong attempts. Please request a new code.'],
            ]);
        }

        $otp->update(['used_at' => now()]);
    }
}
