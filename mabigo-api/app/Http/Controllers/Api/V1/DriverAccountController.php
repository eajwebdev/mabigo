<?php

namespace App\Http\Controllers\Api\V1;

use App\Enums\DocumentStatus;
use App\Enums\DocumentType;
use App\Enums\DriverStatus;
use App\Exceptions\ApiException;
use App\Http\Controllers\Controller;
use App\Http\Requests\DriverProfileRequest;
use App\Http\Resources\DriverDocumentResource;
use App\Http\Resources\DriverSelfResource;
use App\Models\Driver;
use App\Models\DriverDocument;
use App\Services\DocumentImageProcessor;
use App\Services\DriverRegistration;
use App\Services\DriverStatusService;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;
use Illuminate\Support\Facades\Storage;
use Illuminate\Support\Str;
use Illuminate\Validation\Rule;

/** Driver registration: profile, license documents, submit for approval. */
class DriverAccountController extends Controller
{
    public function __construct(
        private readonly DriverRegistration $registration,
        private readonly DriverStatusService $statuses,
    ) {}

    /** GET /driver/me */
    public function me(Request $request): DriverSelfResource
    {
        return DriverSelfResource::make($this->driver($request));
    }

    /** POST /driver/profile (partial updates allowed; resumable wizard) */
    public function updateProfile(DriverProfileRequest $request): DriverSelfResource
    {
        $driver = $this->driver($request);
        $licenseWasExpired = $driver->license_expires_at !== null && $driver->license_expires_at->lte(today());

        $driver->fill($request->driverAttributes());

        if ($request->boolean('consent_tracking') && $driver->consent_tracking_at === null) {
            $driver->consent_tracking_at = now();
        }
        if ($request->boolean('consent_privacy') && $driver->consent_privacy_at === null) {
            $driver->consent_privacy_at = now();
        }

        $sensitiveChanged = $driver->isDirty(DriverRegistration::SENSITIVE_FIELDS);
        $driver->save();

        if ($sensitiveChanged && $this->registration->needsReReview($driver, $licenseWasExpired)) {
            $this->statuses->change($driver, DriverStatus::Pending, 'Driver changed license or vehicle details; needs re-approval.');
        }

        return DriverSelfResource::make($driver->fresh());
    }

    /** POST /driver/documents { type, file } (multipart) */
    public function uploadDocument(Request $request, DocumentImageProcessor $images): JsonResponse
    {
        $data = $request->validate([
            'type' => ['required', Rule::enum(DocumentType::class)],
            'file' => ['required', 'file', 'max:8192', 'mimes:jpg,jpeg,png,heic,heif'],
        ], [
            'file.max' => 'The photo must be 8 MB or smaller.',
            'file.mimes' => 'Please upload a JPG, PNG or HEIC photo.',
        ]);

        $driver = $this->driver($request);
        $type = DocumentType::from($data['type']);
        $licenseWasExpired = $driver->license_expires_at !== null && $driver->license_expires_at->lte(today());
        $disk = Storage::disk(config('mabigo.documents_disk'));

        $jpeg = $images->toJpeg($request->file('file'));
        $path = "drivers/{$driver->id}/{$type->value}-".Str::lower(Str::random(16)).'.jpg';
        $disk->put($path, $jpeg);

        $existing = $driver->documents()->where('type', $type->value)->first();
        if ($existing && $existing->path !== $path) {
            $disk->delete($existing->path);
        }

        /** @var DriverDocument $document */
        $document = DriverDocument::query()->updateOrCreate(
            ['driver_id' => $driver->id, 'type' => $type->value],
            ['path' => $path, 'status' => DocumentStatus::Pending, 'reject_reason' => null, 'reviewed_by' => null, 'reviewed_at' => null],
        );
        $document->touch();

        if ($type === DocumentType::ProfilePhoto) {
            $this->storeThumbnail($driver, $images->thumbnail($request->file('file')));
        }

        if ($type->isLicenseDocument() && $this->registration->needsReReview($driver, $licenseWasExpired)) {
            $this->statuses->change($driver, DriverStatus::Pending, 'Driver uploaded a new license photo; needs re-approval.');
        }

        return response()->json([
            'document' => DriverDocumentResource::make($document->fresh()),
            'missing_documents' => array_map(fn ($t) => $t->value, $driver->fresh()->missingDocumentTypes()),
        ], 201);
    }

    /** POST /driver/submit */
    public function submit(Request $request): DriverSelfResource
    {
        $driver = $this->driver($request);

        match ($driver->status) {
            DriverStatus::Approved => throw new ApiException('Your account is already approved.', 'ALREADY_APPROVED', 409),
            DriverStatus::Pending => throw new ApiException('Your documents are already waiting for review.', 'ALREADY_SUBMITTED', 409),
            DriverStatus::Suspended => throw new ApiException('Your account is suspended. Upload your new license to request a review.', 'SUSPENDED', 403),
            default => null,
        };

        $missing = $this->registration->missingRequirements($driver);

        if ($missing !== []) {
            throw new ApiException('Please complete your registration before submitting.', 'PROFILE_INCOMPLETE', 422, $missing);
        }

        $reason = $driver->status === DriverStatus::Draft ? 'Submitted for approval' : 'Resubmitted for approval';
        $this->statuses->change($driver, DriverStatus::Pending, $reason);

        return DriverSelfResource::make($driver->fresh());
    }

    /** PUT /driver/fcm-token { token } */
    public function fcmToken(Request $request): JsonResponse
    {
        $data = $request->validate(['token' => ['required', 'string', 'max:255']]);
        $request->user()->forceFill(['fcm_token' => $data['token']])->save();

        return response()->json(['message' => 'Saved.']);
    }

    private function driver(Request $request): Driver
    {
        return $request->user()->driver()->with(['barangay', 'user'])->firstOrFail();
    }

    private function storeThumbnail(Driver $driver, string $jpeg): void
    {
        $public = Storage::disk('public');
        $path = "drivers/{$driver->id}/photo-".Str::lower(Str::random(16)).'.jpg';
        $public->put($path, $jpeg);

        if ($driver->photo_path) {
            $public->delete($driver->photo_path);
        }

        $driver->forceFill(['photo_path' => $path])->save();
    }
}
