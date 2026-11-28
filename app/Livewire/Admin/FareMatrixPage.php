<?php

namespace App\Livewire\Admin;

use App\Enums\VehicleType;
use App\Livewire\Admin\Concerns\AdminPage;
use App\Models\AuditLog;
use App\Models\FareMatrix;
use Illuminate\Validation\Rule;
use Livewire\Attributes\Layout;
use Livewire\Attributes\Title;
use Livewire\Component;

#[Layout('components.layouts.admin')]
#[Title('Fare Matrix')]
class FareMatrixPage extends Component
{
    use AdminPage;

    public ?int $editing = null;

    public string $vehicle_type = 'habal_habal';

    public string $base_fare = '';

    public string $per_km = '';

    public string $minimum_fare = '';

    public string $effective_from = '';

    public string $ordinance_no = '';

    public function edit(int $id): void
    {
        $row = FareMatrix::query()->findOrFail($id);
        $this->editing = $row->id;
        $this->vehicle_type = $row->vehicle_type->value;
        $this->base_fare = (string) $row->base_fare;
        $this->per_km = (string) $row->per_km;
        $this->minimum_fare = (string) $row->minimum_fare;
        $this->effective_from = $row->effective_from->toDateString();
        $this->ordinance_no = (string) $row->ordinance_no;
    }

    public function cancel(): void
    {
        $this->reset('editing', 'base_fare', 'per_km', 'minimum_fare', 'effective_from', 'ordinance_no');
    }

    public function save(): void
    {
        $data = $this->validate([
            'vehicle_type' => ['required', Rule::enum(VehicleType::class)],
            'base_fare' => ['required', 'numeric', 'min:0', 'max:9999'],
            'per_km' => ['required', 'numeric', 'min:0', 'max:9999'],
            'minimum_fare' => ['required', 'numeric', 'min:0', 'max:9999'],
            'effective_from' => ['required', 'date'],
            'ordinance_no' => ['nullable', 'string', 'max:60'],
        ]);
        $data['approved_by'] = $this->admin()->id;

        $row = $this->editing ? tap(FareMatrix::query()->findOrFail($this->editing))->update($data) : FareMatrix::query()->create($data);
        AuditLog::record($this->editing ? 'fare.updated' : 'fare.created', $row, $data);

        $this->cancel();
        session()->flash('status', 'Fare saved.');
    }

    public function delete(int $id): void
    {
        $row = FareMatrix::query()->findOrFail($id);
        AuditLog::record('fare.deleted', $row, $row->only(['vehicle_type', 'base_fare', 'per_km', 'minimum_fare', 'effective_from', 'ordinance_no']));
        $row->delete();
    }

    public function render()
    {
        return view('livewire.admin.fare-matrix', [
            'rows' => FareMatrix::query()->with('approver')->orderBy('vehicle_type')->orderByDesc('effective_from')->get(),
            'current' => collect(VehicleType::cases())->mapWithKeys(fn ($t) => [$t->value => FareMatrix::current($t)?->id]),
        ]);
    }
}
