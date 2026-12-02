<?php

namespace App\Livewire\Admin\Drivers;

use App\Enums\DriverStatus;
use App\Models\Barangay;
use App\Models\Driver;
use Illuminate\Database\Eloquent\Builder;
use Livewire\Attributes\Layout;
use Livewire\Attributes\Title;
use Livewire\Attributes\Url;
use Livewire\Component;
use Livewire\WithPagination;

#[Layout('components.layouts.admin')]
#[Title('Drivers')]
class Index extends Component
{
    use WithPagination;

    #[Url(except: '')]
    public string $search = '';

    #[Url(except: '')]
    public string $status = '';

    #[Url(except: '')]
    public string $online = '';

    #[Url(except: '')]
    public string $barangay = '';

    #[Url(except: false)]
    public bool $expiring = false;

    public function updated(): void
    {
        $this->resetPage();
    }

    public function clearFilters(): void
    {
        $this->reset('search', 'status', 'online', 'barangay', 'expiring');
        $this->resetPage();
    }

    public function render()
    {
        $q = Driver::query()->with(['barangay', 'user'])
            ->when($this->search !== '', function (Builder $q) {
                $term = '%'.trim($this->search).'%';
                $q->where(fn (Builder $q) => $q->where('full_name', 'like', $term)
                    ->orWhere('plate_no', 'like', $term)
                    ->orWhere('body_no', 'like', $term)
                    ->orWhere('license_no', 'like', $term)
                    ->orWhereHas('user', fn ($u) => $u->where('phone', 'like', $term))
                    ->orWhereHas('barangay', fn ($b) => $b->where('name', 'like', $term)));
            })
            ->when($this->status !== '', fn ($q) => $q->where('status', $this->status))
            ->when($this->online === '1', fn ($q) => $q->where('is_online', true))
            ->when($this->online === '0', fn ($q) => $q->where('is_online', false))
            ->when($this->barangay !== '', fn ($q) => $q->where('barangay_id', $this->barangay))
            ->when($this->expiring, fn ($q) => $q->whereBetween('license_expires_at', [today()->subYears(5)->toDateString(), today()->addDays(30)->toDateString()]))
            ->orderByRaw("FIELD(status, 'pending', 'resubmit', 'approved', 'suspended', 'rejected', 'draft')")
            ->orderBy('full_name');

        return view('livewire.admin.drivers.index', [
            'drivers' => $q->paginate(25),
            'statuses' => DriverStatus::cases(),
            'counts' => Driver::query()->toBase()->selectRaw('status, COUNT(*) as c')->groupBy('status')->pluck('c', 'status'),
            'barangays' => Barangay::query()->orderBy('name')->get(['id', 'name']),
        ]);
    }
}
