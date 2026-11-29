<?php

namespace App\Livewire\Admin;

use App\Livewire\Admin\Concerns\AdminPage;
use App\Models\AuditLog;
use App\Models\Barangay;
use App\Models\Place;
use App\Support\Geo\Point;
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
    ];

    public function mount(): void
    {
        foreach (array_keys(self::EDITABLE) as $key) {
            $this->values[$key] = Settings::get($key);
        }
    }

    public function saveSettings(): void
    {
        $rules = [];
        foreach (self::EDITABLE as $key => [, $type]) {
            $rules["values.{$key}"] = match ($type) {
                'number' => ['required', 'numeric', 'min:1', 'max:100000'],
                'bool' => ['boolean'],
                default => ['required', 'string', 'max:60'],
            };
        }
        $this->validate($rules);

        $changes = [];
        foreach (self::EDITABLE as $key => [, $type]) {
            $old = Settings::get($key);
            $new = match ($type) {
                'bool' => (bool) $this->values[$key],
                'number' => is_int($old) ? (int) $this->values[$key] : (float) $this->values[$key],
                default => trim((string) $this->values[$key]),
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
            'barangays' => Barangay::query()->withCount('places')->orderBy('name')->get(),
            'places' => Place::query()->with('barangay')->orderBy('name')->get(),
        ]);
    }
}
