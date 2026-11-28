<?php

namespace App\Http\Controllers\Api\V1;

use App\Enums\DriverStatus;
use App\Enums\OtpPurpose;
use App\Enums\UserRole;
use App\Exceptions\ApiException;
use App\Http\Controllers\Controller;
use App\Http\Resources\DriverSelfResource;
use App\Models\User;
use App\Rules\PhMobile;
use App\Services\OtpService;
use App\Support\PhoneNumber;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;

/** Driver login with phone + SMS OTP (no password). */
class DriverAuthController extends Controller
{
    public function __construct(private readonly OtpService $otp) {}

    /** POST /driver/otp/request { phone } */
    public function requestOtp(Request $request): JsonResponse
    {
        $data = $request->validate(['phone' => ['required', 'string', new PhMobile]]);
        $phone = PhoneNumber::normalize($data['phone']);

        $this->ensureDriverPhone($phone);

        return response()->json(['message' => 'Code sent.'] + $this->otp->request($phone, OtpPurpose::DriverLogin));
    }

    /** POST /driver/otp/verify { phone, code } */
    public function verifyOtp(Request $request): JsonResponse
    {
        $data = $request->validate([
            'phone' => ['required', 'string', new PhMobile],
            'code' => ['required', 'digits:6'],
            'device_name' => ['nullable', 'string', 'max:100'],
        ]);
        $phone = PhoneNumber::normalize($data['phone']);

        $this->ensureDriverPhone($phone);
        $this->otp->verify($phone, $data['code'], OtpPurpose::DriverLogin);

        $user = User::query()->firstOrCreate(['phone' => $phone], [
            'role' => UserRole::Driver,
            'name' => 'Driver '.substr($phone, -4),
            'is_active' => true,
        ]);

        if (! $user->is_active) {
            throw new ApiException('This driver account is disabled. Please contact the LGU.', 'ACCOUNT_DISABLED', 403);
        }

        $user->forceFill(['phone_verified_at' => now()])->save();
        $driver = $user->driver ?? $user->driver()->create(['status' => DriverStatus::Draft]);

        // One active session per driver phone.
        $user->tokens()->delete();
        $token = $user->createToken($data['device_name'] ?? 'driver-app', ['driver'])->plainTextToken;

        return response()->json([
            'token' => $token,
            'is_new' => $driver->wasRecentlyCreated,
            'driver' => DriverSelfResource::make($driver->fresh()),
        ]);
    }

    /** POST /driver/logout */
    public function logout(Request $request): JsonResponse
    {
        $user = $request->user();
        $user->driver?->forceFill(['is_online' => false])->save();
        $user->currentAccessToken()?->delete();

        return response()->json(['message' => 'Logged out.']);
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
