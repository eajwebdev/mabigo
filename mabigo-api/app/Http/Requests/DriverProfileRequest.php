<?php

namespace App\Http\Requests;

use App\Enums\VehicleType;
use App\Rules\PhMobile;
use App\Support\PhoneNumber;
use Illuminate\Foundation\Http\FormRequest;
use Illuminate\Validation\Rule;

/**
 * POST /driver/profile. Every field is optional so the app can save after
 * each wizard step; completeness is checked by POST /driver/submit.
 */
class DriverProfileRequest extends FormRequest
{
    public function authorize(): bool
    {
        return true;
    }

    protected function prepareForValidation(): void
    {
        $upper = fn ($v) => is_string($v) ? strtoupper(trim(preg_replace('/\s+/', ' ', $v))) : $v;

        $merge = [];
        foreach (['plate_no', 'body_no', 'license_no', 'license_restriction_codes', 'lgu_permit_no'] as $field) {
            if ($this->has($field)) {
                $merge[$field] = $upper($this->input($field));
            }
        }

        $this->merge($merge);
    }

    public function rules(): array
    {
        $driverId = $this->user()->driver->id;

        return [
            'full_name' => ['sometimes', 'string', 'min:3', 'max:150'],
            'birthdate' => ['sometimes', 'date', 'before_or_equal:'.today()->subYears(18)->toDateString()],
            'barangay_id' => ['sometimes', 'integer', Rule::exists('barangays', 'id')->where('is_active', true)],
            'address' => ['sometimes', 'string', 'max:255'],
            'emergency_contact_name' => ['sometimes', 'string', 'max:150'],
            'emergency_contact_phone' => ['sometimes', 'string', new PhMobile],

            'vehicle_type' => ['sometimes', Rule::enum(VehicleType::class)],
            'plate_no' => ['sometimes', 'nullable', 'string', 'max:20', 'regex:/^[A-Z0-9 \-]+$/'],
            'body_no' => ['sometimes', 'nullable', 'string', 'max:20'],
            'vehicle_make' => ['sometimes', 'nullable', 'string', 'max:60'],
            'vehicle_color' => ['sometimes', 'nullable', 'string', 'max:30'],

            'license_no' => ['sometimes', 'string', 'max:30', Rule::unique('drivers', 'license_no')->ignore($driverId)],
            'license_expires_at' => ['sometimes', 'date', 'after:today'],
            'license_restriction_codes' => ['sometimes', 'nullable', 'string', 'max:30'],

            'lgu_permit_no' => ['sometimes', 'nullable', 'string', 'max:40'],

            'consent_tracking' => ['sometimes', 'accepted'],
            'consent_privacy' => ['sometimes', 'accepted'],
        ];
    }

    public function messages(): array
    {
        return [
            'birthdate.before_or_equal' => 'You must be at least 18 years old to drive for MabiGo.',
            'license_expires_at.after' => 'Your driver\'s license must not be expired.',
            'license_no.unique' => 'This license number is already registered.',
            'consent_tracking.accepted' => 'You must agree to location tracking while online.',
            'consent_privacy.accepted' => 'You must agree to the Data Privacy notice.',
        ];
    }

    /** @return array<string, mixed> attributes for Driver::fill() */
    public function driverAttributes(): array
    {
        $data = collect($this->validated())->except(['consent_tracking', 'consent_privacy'])->all();

        if (isset($data['emergency_contact_phone'])) {
            $data['emergency_contact_phone'] = PhoneNumber::normalize($data['emergency_contact_phone']);
        }

        return $data;
    }
}
