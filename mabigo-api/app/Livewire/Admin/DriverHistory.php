<?php

namespace App\Livewire\Admin;

use App\Enums\DriverStatus;
use App\Models\AuditLog;
use App\Models\Driver;
use App\Services\DriverHistoryService;
use Livewire\Attributes\Layout;
use Livewire\Attributes\Title;
use Livewire\Attributes\Url;
use Livewire\Component;

#[Layout('components.layouts.admin')]
#[Title('Driver History')]
class DriverHistory extends Component
{
    #[Url]
    public ?int $driver = null;

    #[Url]
    public string $date = '';

    public function mount(): void
    {
        $this->date = $this->date ?: today()->toDateString();
    }

    public function updated(): void
    {
        // Full reload so the map script re-initialises with the new day.
        $this->redirectRoute('admin.history', ['driver' => $this->driver, 'date' => $this->date], navigate: true);
    }

    public function render(DriverHistoryService $history)
    {
        $selected = $this->driver ? Driver::query()->find($this->driver) : null;
        $day = $selected ? $history->forDay($selected, $this->date) : null;

        if ($selected) {
            AuditLog::record('history.viewed', $selected, ['date' => $this->date]);
        }

        return view('livewire.admin.driver-history', [
            'drivers' => Driver::query()->whereIn('status', [DriverStatus::Approved->value, DriverStatus::Suspended->value])->orderBy('full_name')->get(['id', 'full_name', 'plate_no', 'body_no', 'vehicle_type']),
            'selected' => $selected,
            'day' => $day,
        ]);
    }
}
