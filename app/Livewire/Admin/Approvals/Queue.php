<?php

namespace App\Livewire\Admin\Approvals;

use App\Enums\DriverStatus;
use App\Models\Driver;
use Livewire\Attributes\Layout;
use Livewire\Attributes\On;
use Livewire\Attributes\Title;
use Livewire\Component;

/** Pending drivers, oldest first (the most important page for LGU staff). */
#[Layout('components.layouts.admin')]
#[Title('Driver Approvals')]
class Queue extends Component
{
    #[On('driver-submitted')]
    public function refresh(): void {}

    public function render()
    {
        return view('livewire.admin.approvals.queue', [
            'pending' => Driver::query()->with(['barangay', 'user'])->withCount('documents')
                ->where('status', DriverStatus::Pending->value)
                ->orderBy('submitted_at')->orderBy('id')->get(),
            'resubmit' => Driver::query()->with(['barangay'])
                ->where('status', DriverStatus::Resubmit->value)
                ->orderByDesc('updated_at')->limit(20)->get(),
        ]);
    }
}
