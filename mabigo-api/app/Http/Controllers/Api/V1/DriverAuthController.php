<?php

namespace App\Http\Controllers\Api\V1;

use App\Enums\DriverStatus;
use App\Enums\OtpPurpose;
use App\Enums\UserRole;
use App\Exceptions\ApiException;
use App\Http\Controllers\Controller;
use App\Http\Resources\DriverSelfResource;
use App\Models\Driver;
use App\Models\User;
use App\Rules\PhMobile;
use App\Services\Google\GoogleIdentity;
use App\Services\Google\GoogleIdTokenVerifier;
use App\Services\OtpService;
use App\Services\Sms\SmsGateway;
use App\Support\PhoneNumber;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;

/** Driver login with phone + SMS OTP (no password), or Google once the phone has been verified. */
class DriverAuthController extends Controller
{
    public function __construct(private readonly OtpService $otp, private readonly GoogleIdTokenVerifier $google) {}

    /** POST /driver/otp/request { phone } */
    public function requestOtp(Request $request): JsonResponse
    {
        $data = $request->validate(['phone' => ['required', 'string', new PhMobile]]);
        $phone = PhoneNumber::normalize($data['phone']);

        $this->ensureDriverPhone($phone);

        if (! SmsGateway::canDeliverCodes()) {
            throw new ApiException('SMS codes are not available yet. Please use "Continue with Google".', 'SMS_UNAVAILABLE', 503);
        }

        return response()->json(['message' => 'Code sent.'] + $this->otp->request($phone, OtpPurpose::DriverLogin));
    }

    /** POST /driver/otp/verify { phone, code, google_id_token? } (the Google account is linked to this driver) */
    public function verifyOtp(Request $request): JsonResponse
    {
        $data = $request->validate([
            'phone' => ['required', 'string', new PhMobile],
            'code' => ['required', 'digits:6'],
            'device_name' => ['nullable', 'string', 'max:100'],
            'google_id_token' => ['nullable', 'string', 'max:4096'],
        ]);
        $phone = PhoneNumber::normalize($data['phone']);

        $this->ensureDriverPhone($phone);
        $identity = filled($data['google_id_token'] ?? null) ? $this->google->verify($data['google_id_token']) : null;
        $this->ensureGoogleIsFree($identity, $phone);
        $this->otp->verify($phone, $data['code'], OtpPurpose::DriverLogin);

        $user = User::query()->firstOrCreate(['phone' => $phone], [
            'role' => UserRole::Driver,
            'name' => 'Driver '.substr($phone, -4),
            'is_active' => true,
        ]);

        if (! $user->is_active) {
            throw new ApiException('This driver account is disabled. Please contact the LGU.', 'ACCOUNT_DISABLED', 403);
        }

        $user->forceFill(['phone_verified_at' => now()] + ($identity ? ['google_sub' => $identity->sub, 'google_email' => $identity->email] : []))->save();
        $driver = $user->driver ?? $user->driver()->create(['status' => DriverStatus::Draft, 'full_name' => $identity?->name]);

        return response()->json($this->session($user, $driver, $data['device_name'] ?? null));
    }

    /**
     * POST /driver/google { google_id_token, phone? }.
     * With SMS set up, a Google account works only after it was linked to a phone verified by
     * SMS (Brief 3.2): until then the app gets linked=false and continues with the phone number.
     * Without SMS (Admin > Settings > SMS not set), the driver types the number instead
     * (phone_required=true, then call again with phone). The number stays "not verified by SMS"
     * and the LGU checks it when approving the driver.
     */
    public function google(Request $request): JsonResponse
    {
        $data = $request->validate([
            'google_id_token' => ['required', 'string', 'max:4096'],
            'device_name' => ['nullable', 'string', 'max:100'],
            'phone' => ['nullable', 'string', new PhMobile],
        ]);

        $identity = $this->google->verify($data['google_id_token']);
        $user = User::query()->where('google_sub', $identity->sub)->first();

        if ($user === null || ! $user->isDriver()) {
            if (SmsGateway::canDeliverCodes() || blank($data['phone'] ?? null)) {
                return response()->json([
                    'linked' => false,
                    'phone_required' => ! SmsGateway::canDeliverCodes(),
                    'name' => $identity->name,
                    'email' => $identity->email,
                ]);
            }

            if ($user !== null) {
                throw new ApiException('This Google account is already used by another account.', 'GOOGLE_IN_USE', 409);
            }

            $user = $this->createGoogleDriver($identity, PhoneNumber::normalize($data['phone']));
        }

        if (! $user->is_active) {
            throw new ApiException('This driver account is disabled. Please contact the LGU.', 'ACCOUNT_DISABLED', 403);
        }

        $driver = $user->driver ?? $user->driver()->create(['status' => DriverStatus::Draft]);

        return response()->json(['linked' => true] + $this->session($user, $driver, $data['device_name'] ?? null));
    }

    /** POST /driver/logout */
    public function logout(Request $request): JsonResponse
    {
        $user = $request->user();
        $user->driver?->forceFill(['is_online' => false])->save();
        $user->currentAccessToken()?->delete();

        return response()->json(['message' => 'Logged out.']);
    }

    /** @return array{token: string, is_new: bool, driver: DriverSelfResource} */
    private function session(User $user, Driver $driver, ?string $deviceName): array
    {
        // One active session per driver.
        $user->tokens()->delete();

        return [
            'token' => $user->createToken($deviceName ?? 'driver-app', ['driver'])->plainTextToken,
            'is_new' => $driver->wasRecentlyCreated,
            'driver' => DriverSelfResource::make($driver->fresh()),
        ];
    }

    /** No SMS provider: a new driver from a Google account and a typed (unverified) number. */
    private function createGoogleDriver(GoogleIdentity $identity, string $phone): User
    {
        $this->ensureDriverPhone($phone);

        // Someone else's existing account must not be taken over by typing its number.
        if (User::query()->where('phone', $phone)->exists()) {
            throw new ApiException('This number is already registered. Sign in with the Google account you used before, or ask the LGU office for help.', 'PHONE_IN_USE', 409, [
                'phone' => ['This number is already registered.'],
            ]);
        }

        $user = User::query()->create([
            'role' => UserRole::Driver,
            'name' => $identity->name ?: 'Driver '.substr($phone, -4),
            'phone' => $phone,
            'is_active' => true,
        ]);
        $user->forceFill(['google_sub' => $identity->sub, 'google_email' => $identity->email, 'phone_verified_at' => null])->save();
        $user->driver()->create(['status' => DriverStatus::Draft, 'full_name' => $identity->name]);

        return $user->fresh();
    }

    /** One Google account = one driver. */
    private function ensureGoogleIsFree(?GoogleIdentity $identity, string $phone): void
    {
        if ($identity && User::query()->where('google_sub', $identity->sub)->where(fn ($q) => $q->whereNull('phone')->orWhere('phone', '!=', $phone))->exists()) {
            throw new ApiException('This Google account is already used by another driver.', 'GOOGLE_IN_USE', 409);
        }
    }

    private function ensureDriverPhone(string $phone): void
    {
        $existing = User::query()->where('phone', $phone)->first();

        if ($existing && ! $existing->isDriver()) {
            throw new ApiException('This number belongs to an admin account.', 'PHONE_IN_USE', 422, [
                'phone' => ['This number belongs to an admin account.'],
            ]);
        }
    }
}
