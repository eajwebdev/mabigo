<?php

namespace App\Http\Controllers\Api\V1;

use App\Enums\OtpPurpose;
use App\Exceptions\ApiException;
use App\Http\Controllers\Controller;
use App\Http\Middleware\EnsureGuestActive;
use App\Http\Resources\GuestResource;
use App\Models\BlockedContact;
use App\Models\Guest;
use App\Rules\PhMobile;
use App\Services\Google\GoogleIdentity;
use App\Services\Google\GoogleIdTokenVerifier;
use App\Services\OtpService;
use App\Support\PhoneNumber;
use App\Support\Settings;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;

/** Passengers: no registration, just a guest session per device (Brief 3.1). */
class GuestController extends Controller
{
    public function __construct(private readonly OtpService $otp, private readonly GoogleIdTokenVerifier $google) {}

    /** POST /guest/session { device_uuid, name, phone, otp_code?, google_id_token? } */
    public function session(Request $request): JsonResponse
    {
        $data = $request->validate([
            'device_uuid' => ['required', 'uuid'],
            'name' => ['required', 'string', 'min:2', 'max:150'],
            'phone' => ['required', 'string', new PhMobile],
            'otp_code' => ['nullable', 'digits:6'],
            'google_id_token' => ['nullable', 'string', 'max:4096'],
        ]);

        $identity = filled($data['google_id_token'] ?? null) ? $this->google->verify($data['google_id_token']) : null;
        $uuid = strtolower($data['device_uuid']);
        $phone = PhoneNumber::normalize($data['phone']);
        $guest = Guest::query()->where('device_uuid', $uuid)->first();

        $this->ensureNotBlocked($phone, $uuid, $guest, $identity);

        $verifiedAt = ($guest && $guest->phone === $phone) ? $guest->phone_verified_at : null;

        if (Settings::bool('require_passenger_otp') && $verifiedAt === null) {
            if (blank($data['otp_code'] ?? null)) {
                throw new ApiException('Please verify your mobile number first.', 'OTP_REQUIRED', 403);
            }

            $this->otp->verify($phone, $data['otp_code'], OtpPurpose::GuestVerify);
            $verifiedAt = now();
        }

        // Same device = same guest row (update, never duplicate).
        $guest = Guest::query()->updateOrCreate(['device_uuid' => $uuid], [
            'name' => trim($data['name']),
            'phone' => $phone,
            'phone_verified_at' => $verifiedAt,
            'last_seen_at' => now(),
        ] + ($identity ? ['google_sub' => $identity->sub, 'google_email' => $identity->email] : []));

        $guest->tokens()->delete();
        $token = $guest->createToken('guest', ['guest'])->plainTextToken;

        return response()->json([
            'token' => $token,
            'guest' => GuestResource::make($guest),
        ], $guest->wasRecentlyCreated ? 201 : 200);
    }

    /**
     * POST /guest/google { google_id_token }: fills in the welcome form.
     * Optional: passengers still need no account (Brief 3.1). The name and number come from this
     * Google account's last trip profile, so a new phone does not have to be set up again.
     */
    public function google(Request $request): JsonResponse
    {
        $data = $request->validate(['google_id_token' => ['required', 'string', 'max:4096']]);
        $identity = $this->google->verify($data['google_id_token']);
        $known = Guest::query()->where('google_sub', $identity->sub)->latest('last_seen_at')->first();

        return response()->json([
            'name' => $known?->name ?? $identity->name,
            'email' => $identity->email,
            'phone' => $known?->phone,
        ]);
    }

    /** POST /guest/otp/request { phone } (only when require_passenger_otp is on) */
    public function requestOtp(Request $request): JsonResponse
    {
        $data = $request->validate(['phone' => ['required', 'string', new PhMobile]]);

        if (! Settings::bool('require_passenger_otp')) {
            throw new ApiException('Phone verification is not required.', 'OTP_NOT_REQUIRED', 409);
        }

        $phone = PhoneNumber::normalize($data['phone']);
        $this->ensureNotBlocked($phone, null, null);

        return response()->json(['message' => 'Code sent.'] + $this->otp->request($phone, OtpPurpose::GuestVerify));
    }

    /** GET /guest/me */
    public function me(Request $request): GuestResource
    {
        return GuestResource::make($request->user());
    }

    /** PUT /guest/profile { name?, phone?, otp_code? } */
    public function updateProfile(Request $request): GuestResource
    {
        /** @var Guest $guest */
        $guest = $request->user();

        $data = $request->validate([
            'name' => ['sometimes', 'string', 'min:2', 'max:150'],
            'phone' => ['sometimes', 'string', new PhMobile],
            'otp_code' => ['nullable', 'digits:6'],
        ]);

        if (isset($data['name'])) {
            $guest->name = trim($data['name']);
        }

        if (isset($data['phone'])) {
            $phone = PhoneNumber::normalize($data['phone']);

            if ($phone !== $guest->phone) {
                $this->ensureNotBlocked($phone, $guest->device_uuid, null);
                $guest->phone_verified_at = null;

                if (Settings::bool('require_passenger_otp')) {
                    if (blank($data['otp_code'] ?? null)) {
                        throw new ApiException('Please verify your new mobile number.', 'OTP_REQUIRED', 403);
                    }
                    $this->otp->verify($phone, $data['otp_code'], OtpPurpose::GuestVerify);
                    $guest->phone_verified_at = now();
                }

                $guest->phone = $phone;
            }
        }

        $guest->save();

        return GuestResource::make($guest);
    }

    /** PUT /guest/fcm-token { token } */
    public function fcmToken(Request $request): JsonResponse
    {
        $data = $request->validate(['token' => ['required', 'string', 'max:255']]);
        $request->user()->forceFill(['fcm_token' => $data['token']])->save();

        return response()->json(['message' => 'Saved.']);
    }

    private function ensureNotBlocked(string $phone, ?string $uuid, ?Guest $guest, ?GoogleIdentity $identity = null): void
    {
        $blocked = BlockedContact::isBlocked($phone, $uuid)
            || ($guest?->isTemporarilyBlocked() ?? false)
            || Guest::query()->where('phone', $phone)->where('blocked_until', '>', now())->exists()
            || ($identity && Guest::query()->where('google_sub', $identity->sub)->where('blocked_until', '>', now())->exists());

        if ($blocked) {
            throw EnsureGuestActive::blocked();
        }
    }
}
