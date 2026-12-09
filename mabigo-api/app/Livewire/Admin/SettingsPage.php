<?php

namespace App\Livewire\Admin;

use App\Livewire\Admin\Concerns\AdminPage;
use App\Models\AuditLog;
use App\Models\Barangay;
use App\Models\Place;
use App\Rules\PhMobile;
use App\Services\Sms\SmsGateway;
use App\Support\Geo\Point;
use App\Support\LguSetup;
use App\Support\PhoneNumber;
use App\Support\Settings;
use Illuminate\Validation\Rule;
use Livewire\Attributes\Layout;
use Livewire\Attributes\Title;
use Livewire\Component;

#[Layout('components.layouts.admin')]
#[Title('Settings')]
class SettingsPage extends Component
{
    use AdminPage;

    /** @var array<string, mixed> */
    public array $values = [];

    // barangay / place editor
    public string $editKind = ''; // barangay | place

    public ?int $editId = null;

    public string $editName = '';

    public ?int $editBarangayId = null;

    public ?float $lat = null;

    public ?float $lng = null;

    public bool $editActive = true;

    // SMS provider
    public string $smsProvider = 'log';

    /** Typed only to change the key; empty keeps the saved one. Never filled from the server. */
    public string $smsApiKey = '';

    public string $smsSender = '';

    public string $testPhone = '';

    public const EDITABLE = [
        'max_passengers_habal_habal' => ['Max passengers: habal-habal', 'number'],
        'max_passengers_pedicab' => ['Max passengers: pedicab', 'number'],
        'search_radius_km' => ['Search radius (km)', 'number'],
        'max_drivers_offered' => ['Drivers offered per round', 'number'],
        'offer_timeout_seconds' => ['Offer timeout (seconds)', 'number'],
        'escalate_after_seconds' => ['Widen search after (seconds)', 'number'],
        'ride_expire_minutes' => ['Ride expires after (minutes)', 'number'],
        'driver_locations_retention_days' => ['Keep idle tracking (days)', 'number'],
        'ride_locations_retention_days' => ['Keep trip breadcrumbs (days)', 'number'],
        'lgu_hotline' => ['LGU hotline (SOS)', 'text'],
        'dpo_contact' => ['Data Protection Officer (name and contact)', 'text'],
        'legal_approved' => ['Privacy policy and terms approved by the LGU', 'bool'],
        'require_passenger_otp' => ['Require passenger SMS verification', 'bool'],
        'require_lgu_permit' => ['Require LGU permit / franchise for drivers', 'bool'],
        'emergency_number' => ['National emergency number', 'required_text'],
        'radius_multiplier' => ['Widen search by', 'number'],
        'max_search_radius_km' => ['Largest search radius (km)', 'number'],
        'no_show_wait_minutes' => ['Driver waits before "No-show" (minutes)', 'number'],
        'road_factor' => ['Road distance factor', 'number'],
        'tracking_idle_interval_seconds' => ['Online, no trip: send location every', 'number'],
        'tracking_idle_min_distance_m' => ['Online, no trip: only after moving', 'number'],
        'tracking_trip_interval_seconds' => ['On a trip: send location every', 'number'],
        'tracking_trip_min_distance_m' => ['On a trip: only after moving', 'number'],
        'guest_booking_attempts' => ['Bookings allowed in a short time', 'number'],
        'guest_booking_attempts_window_minutes' => ['…within this many minutes', 'number'],
        'guest_no_show_threshold' => ['No-shows before a passenger is blocked', 'number'],
        'guest_no_show_window_days' => ['…counted over the last', 'number'],
        'guest_no_show_block_days' => ['Block lasts', 'number'],
        'license_warn_days' => ['Warn drivers before license expiry (days)', 'list'],
        'service_area_south' => ['South edge (latitude)', 'number'],
        'service_area_north' => ['North edge (latitude)', 'number'],
        'service_area_west' => ['West edge (longitude)', 'number'],
        'service_area_east' => ['East edge (longitude)', 'number'],
    ];

    /** Validation that differs from the default for its type. */
    public const RULES = [
        'radius_multiplier' => ['required', 'numeric', 'between:1,5'],
        'max_search_radius_km' => ['required', 'numeric', 'between:1,100'],
        'road_factor' => ['required', 'numeric', 'between:1,3'],
        'tracking_idle_interval_seconds' => ['required', 'integer', 'between:5,600'],
        'tracking_trip_interval_seconds' => ['required', 'integer', 'between:2,120'],
        'tracking_idle_min_distance_m' => ['required', 'integer', 'between:1,1000'],
        'tracking_trip_min_distance_m' => ['required', 'integer', 'between:1,500'],
        'service_area_south' => ['required', 'numeric', 'between:-90,90'],
        'service_area_north' => ['required', 'numeric', 'between:-90,90', 'gt:values.service_area_south'],
        'service_area_west' => ['required', 'numeric', 'between:-180,180'],
        'service_area_east' => ['required', 'numeric', 'between:-180,180', 'gt:values.service_area_west'],
        'license_warn_days' => ['required', 'string', 'max:30', 'regex:/^\\s*\\d{1,3}(\\s*,\\s*\\d{1,3})*\\s*$/'],
        'emergency_number' => ['required', 'string', 'max:20'],
    ];

    /**
     * How the settings page groups the fields: key => [plain-language hint, unit shown in the field].
     * Every EDITABLE key appears exactly once.
     */
    public const GROUPS = [
        'Contacts and privacy' => [
            'lgu_hotline' => ['Shown on the SOS screen and texted when a passenger or driver presses SOS.', null],
            'emergency_number' => ['National emergency number, shown on the SOS screen next to the LGU hotline.', null],
            'dpo_contact' => ['Shown on the public privacy page (Data Privacy Act, RA 10173).', null],
            'legal_approved' => ['Turn on after the DPO approves the privacy policy and terms. Removes the "Draft" notice.', null],
        ],
        'Booking' => [
            'max_passengers_habal_habal' => [null, 'people'],
            'max_passengers_pedicab' => [null, 'people'],
            'search_radius_km' => ['How far from the pickup to look for drivers.', 'km'],
            'max_drivers_offered' => ['How many nearby drivers see the booking at once.', 'drivers'],
            'offer_timeout_seconds' => ['Time each driver has to accept.', 'sec'],
            'escalate_after_seconds' => ['If nobody accepts, look farther after this.', 'sec'],
            'ride_expire_minutes' => ['Then the booking ends as "No driver found".', 'min'],
        ],
        'Location history' => [
            'driver_locations_retention_days' => ['Idle driver positions are deleted after this.', 'days'],
            'ride_locations_retention_days' => ['Trip routes are deleted after this.', 'days'],
        ],
        'Verification' => [
            'require_passenger_otp' => ['Passengers confirm their number by SMS before booking. Uses SMS credits.', null],
            'require_lgu_permit' => ['Drivers must upload an LGU permit or franchise before approval.', null],
        ],
        'Search, distance and no-show' => [
            'radius_multiplier' => ['Each time nobody accepts, the search radius is multiplied by this (2 = doubles).', '×'],
            'max_search_radius_km' => ['The search never goes farther than this.', 'km'],
            'no_show_wait_minutes' => ['After arriving, the driver can mark "Passenger did not show" after this.', 'min'],
            'road_factor' => ['Roads are longer than a straight line. Distance and fare = straight line × this (1.4 = 40% longer).', '×'],
        ],
        'Service area (where bookings are allowed)' => [
            'service_area_south' => ['Pickups outside this box are refused. Example: 9.60', null],
            'service_area_north' => ['Example: 9.85', null],
            'service_area_west' => ['Example: 122.85', null],
            'service_area_east' => ['Example: 123.15', null],
        ],
        'Driver tracking' => [
            'tracking_idle_interval_seconds' => ['Lower = more exact map, more battery and data.', 'sec'],
            'tracking_idle_min_distance_m' => [null, 'm'],
            'tracking_trip_interval_seconds' => ['Lower = smoother live map for the passenger.', 'sec'],
            'tracking_trip_min_distance_m' => [null, 'm'],
        ],
        'Passenger rules (anti-abuse)' => [
            'guest_booking_attempts' => ['Stops someone from sending many bookings at once.', 'bookings'],
            'guest_booking_attempts_window_minutes' => [null, 'min'],
            'guest_no_show_threshold' => ['A passenger who keeps not showing up is blocked for a while.', 'times'],
            'guest_no_show_window_days' => [null, 'days'],
            'guest_no_show_block_days' => [null, 'days'],
        ],
        'Drivers' => [
            'license_warn_days' => ['Drivers get an SMS this many days before their license expires. Separate with commas, e.g. 30, 7', null],
        ],
    ];

    public function mount(): void
    {
        $this->smsProvider = SmsGateway::provider();
        $this->smsSender = SmsGateway::senderName();

        foreach (self::EDITABLE as $key => [, $type]) {
            $value = Settings::get($key);
            // The seeded "TODO" placeholder shows as an empty field marked "Not set yet".
            $this->values[$key] = $type === 'text' && ! LguSetup::isReal($value) ? '' : $value;
        }
    }

    public function saveSettings(): void
    {
        $rules = [];
        foreach (self::EDITABLE as $key => [, $type]) {
            $rules["values.{$key}"] = self::RULES[$key] ?? match ($type) {
                'number' => ['required', 'numeric', 'min:1', 'max:100000'],
                'bool' => ['boolean'],
                default => ['nullable', 'string', 'max:60'],
            };
        }
        $this->validate($rules);

        $changes = [];
        foreach (self::EDITABLE as $key => [, $type]) {
            $old = Settings::get($key);
            $new = match ($type) {
                'bool' => (bool) $this->values[$key],
                'required_text' => trim((string) $this->values[$key]),
                'list' => implode(', ', array_map('intval', preg_split('/\\s*,\\s*/', trim((string) $this->values[$key])))),
                'number' => is_int($old) ? (int) $this->values[$key] : (float) $this->values[$key],
                // Empty keeps the "not set" placeholder that the apps and preflight understand.
                default => trim((string) $this->values[$key]) ?: 'TODO',
            };

            if ($old !== $new) {
                Settings::set($key, $new, $this->admin()->id);
                $changes[$key] = ['from' => $old, 'to' => Settings::get($key)];
            }
        }

        if ($changes !== []) {
            AuditLog::record('settings.updated', null, $changes);
        }

        session()->flash('status', 'Settings saved.');
    }

    public function saveSms(): void
    {
        $this->validate([
            'smsProvider' => ['required', Rule::in(array_keys(SmsGateway::PROVIDERS))],
            'smsApiKey' => ['nullable', 'string', 'max:200'],
            'smsSender' => ['nullable', 'string', 'max:11', 'regex:/^[A-Za-z0-9 ]*$/'],
        ], [
            'smsSender.max' => 'Sender names are at most 11 letters or numbers.',
            'smsSender.regex' => 'Use letters and numbers only.',
        ]);

        if ($this->smsProvider !== 'log' && trim($this->smsApiKey) === '' && SmsGateway::apiKey() === '') {
            $this->addError('smsApiKey', 'Enter the API key from your SMS provider.');

            return;
        }

        $before = ['provider' => SmsGateway::provider(), 'sender' => SmsGateway::senderName()];
        Settings::set('sms_provider', $this->smsProvider, $this->admin()->id);
        Settings::set('sms_sender_name', trim($this->smsSender), $this->admin()->id);
        $keyChanged = trim($this->smsApiKey) !== '';
        if ($keyChanged) {
            Settings::setSecret('sms_api_key', $this->smsApiKey, $this->admin()->id);
        }

        // The key itself never goes into the audit log.
        AuditLog::record('settings.sms_updated', null, [
            'from' => $before,
            'to' => ['provider' => $this->smsProvider, 'sender' => trim($this->smsSender)],
            'api_key_changed' => $keyChanged,
        ]);

        $this->smsApiKey = '';
        session()->flash('status', 'SMS settings saved.');
    }

    public function removeSmsKey(): void
    {
        Settings::setSecret('sms_api_key', null, $this->admin()->id);
        AuditLog::record('settings.sms_updated', null, ['api_key_removed' => true]);
        session()->flash('status', 'Saved API key removed.');
    }

    /** Sends right away (not queued) so the admin sees the provider's answer. */
    public function sendTestSms(): void
    {
        $this->validate(['testPhone' => ['required', 'string', new PhMobile]], ['testPhone.required' => 'Enter a mobile number for the test.']);

        if (! SmsGateway::isConfigured()) {
            $this->addError('testPhone', 'Save a provider and API key first.');

            return;
        }

        try {
            SmsGateway::sender()->send(PhoneNumber::normalize($this->testPhone), 'MabiGo test message. SMS is working.');
            session()->flash('status', 'Test SMS sent to '.$this->testPhone.'. It should arrive within a minute.');
        } catch (\Throwable $e) {
            report($e);
            $this->addError('testPhone', 'Sending failed: '.$e->getMessage().'. Check the API key, credits and sender name.');
        }
    }

    public function editBarangay(?int $id = null): void
    {
        $b = $id ? Barangay::query()->findOrFail($id) : null;
        $this->editKind = 'barangay';
        $this->editId = $b?->id;
        $this->editName = $b?->name ?? '';
        $this->lat = $b?->center->lat;
        $this->lng = $b?->center->lng;
        $this->editActive = $b?->is_active ?? true;
    }

    public function editPlace(?int $id = null): void
    {
        $p = $id ? Place::query()->findOrFail($id) : null;
        $this->editKind = 'place';
        $this->editId = $p?->id;
        $this->editName = $p?->name ?? '';
        $this->editBarangayId = $p?->barangay_id;
        $this->lat = $p?->location->lat;
        $this->lng = $p?->location->lng;
        $this->editActive = $p?->is_active ?? true;
    }

    public function cancelEdit(): void
    {
        $this->reset('editKind', 'editId', 'editName', 'editBarangayId', 'lat', 'lng', 'editActive');
    }

    public function saveLocation(): void
    {
        $table = $this->editKind === 'barangay' ? 'barangays' : 'places';
        $this->validate([
            'editName' => ['required', 'string', 'max:150', $this->editKind === 'barangay' ? Rule::unique('barangays', 'name')->ignore($this->editId) : 'string'],
            'lat' => ['required', 'numeric', 'between:-90,90'],
            'lng' => ['required', 'numeric', 'between:-180,180'],
            'editBarangayId' => [$this->editKind === 'place' ? 'required' : 'nullable', 'nullable', 'exists:barangays,id'],
        ], ['lat.required' => 'Click the map to set the pin.']);

        $point = Point::make($this->lat, $this->lng);

        if ($this->editKind === 'barangay') {
            $row = Barangay::query()->updateOrCreate(['id' => $this->editId], ['name' => $this->editName, 'center' => $point, 'is_active' => $this->editActive]);
        } else {
            $row = Place::query()->updateOrCreate(['id' => $this->editId], ['name' => $this->editName, 'barangay_id' => $this->editBarangayId, 'location' => $point, 'is_active' => $this->editActive]);
        }

        AuditLog::record($table.'.saved', $row, ['name' => $this->editName, 'lat' => $this->lat, 'lng' => $this->lng, 'active' => $this->editActive]);
        cache()->forget('api.barangays');
        cache()->forget('api.places');

        $this->cancelEdit();
        session()->flash('status', 'Saved.');
    }

    public function render()
    {
        return view('livewire.admin.settings', [
            'smsConfigured' => SmsGateway::isConfigured(),
            'smsKeySaved' => Settings::hasSecret('sms_api_key'),
            'smsKeyFromEnv' => ! Settings::hasSecret('sms_api_key') && filled(config('services.sms.api_key')),
            'googleReady' => filled(config('services.google.client_id')),
            'barangays' => Barangay::query()->withCount('places')->orderBy('name')->get(),
            'places' => Place::query()->with('barangay')->orderBy('name')->get(),
        ]);
    }
}
