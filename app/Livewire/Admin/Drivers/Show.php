<?php

namespace App\Livewire\Admin\Drivers;

use App\Livewire\Admin\Concerns\AdminPage;
use App\Models\Driver;
use App\Models\Report;
use App\Services\DriverApprovalService;
use Livewire\Attributes\Layout;
use Livewire\Attributes\Title;
use Livewire\Component;

#[Layout('components.layouts.admin')]
#[Title('Driver')]
class Show extends Component
{
    use AdminPage;

    public Driver $driver;

    public bool $suspendOpen = false;

    public string $suspendReason = '';

    public function suspend(DriverApprovalService $approvals): void
    {
        $this->validate(['suspendReason' => 'required|string|min:3|max:255'], ['suspendReason.required' => 'A reason is required.']);
        $this->attempt(fn () => $approvals->suspend($this->driver->fresh(), $this->admin(), $this->suspendReason), 'Driver suspended and notified.');
        $this->suspendOpen = false;
        $this->suspendReason = '';
    }

    public function reinstate(DriverApprovalService $approvals): void
    {
        $this->attempt(fn () => $approvals->reinstate($this->driver->fresh(), $this->admin()), 'Driver reinstated and notified.');
    }

    public function forceOffline(DriverApprovalService $approvals): void
    {
        $this->attempt(fn () => $approvals->forceOffline($this->driver->fresh(), $this->admin()), 'Driver set offline.');
    }

    public function render()
    {
        $driver = $this->driver->fresh(['user', 'barangay', 'approver', 'statusLogs.changer']);

        return view('livewire.admin.drivers.show', [
            'd' => $driver,
            'documents' => $driver->documents()->get(),
            'rides' => $driver->rides()->with('guest')->latest('id')->limit(15)->get(),
            'ratings' => $driver->ratings()->latest('id')->limit(10)->get(),
            'reports' => Report::query()->whereIn('ride_id', $driver->rides()->select('id'))->latest('id')->limit(10)->get(),
            'expiringSoon' => $driver->license_expires_at && $driver->license_expires_at->lte(today()->addDays(30)),
        ]);
    }
}
