<?php

namespace App\Livewire\Admin\Rides;

use App\Enums\RideStatus;
use App\Models\Barangay;
use App\Models\Ride;
use Livewire\Attributes\Layout;
use Livewire\Attributes\Title;
use Livewire\Attributes\Url;
use Livewire\Component;
use Livewire\WithPagination;

#[Layout('components.layouts.admin')]
#[Title('Rides')]
class Index extends Component
{
    use WithPagination;

    #[Url(except: '')]
    public string $date = '';

    #[Url(except: '')]
    public string $status = '';

    #[Url(except: '')]
    public string $barangay = '';

    #[Url(except: '')]
    public string $search = '';

    public function updated(): void
    {
        $this->resetPage();
    }

    public function render()
    {
        $rides = Ride::query()->with(['guest', 'driver', 'dropoffBarangay'])
            ->when($this->date !== '', fn ($q) => $q->whereDate('created_at', $this->date))
            ->when($this->status !== '', fn ($q) => $q->where('status', $this->status))
            ->when($this->barangay !== '', fn ($q) => $q->where('dropoff_barangay_id', $this->barangay))
            ->when($this->search !== '', fn ($q) => $q->where(fn ($q) => $q->where('code', 'like', '%'.trim($this->search).'%')
                ->orWhereHas('guest', fn ($g) => $g->where('phone', 'like', '%'.trim($this->search).'%')->orWhere('name', 'like', '%'.trim($this->search).'%'))))
            ->latest('id')
            ->paginate(25);

        return view('livewire.admin.rides.index', [
            'rides' => $rides,
            'statuses' => RideStatus::cases(),
            'barangays' => Barangay::query()->orderBy('name')->get(['id', 'name']),
        ]);
    }
}
