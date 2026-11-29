<?php

namespace App\Livewire\Admin;

use App\Enums\DriverStatus;
use App\Enums\SosStatus;
use App\Models\Driver;
use App\Models\Ride;
use App\Models\SosAlert;
use Livewire\Attributes\Layout;
use Livewire\Attributes\Title;
use Livewire\Component;

#[Layout('components.layouts.admin')]
#[Title('Dashboard')]
class Dashboard extends Component
{
    public function render()
    {
        return view('livewire.admin.dashboard', [
            'pending' => Driver::query()->where('status', DriverStatus::Pending->value)->count(),
            'online' => Driver::query()->where('is_online', true)->count(),
            'ridesToday' => Ride::query()->whereDate('created_at', today())->count(),
            'openSos' => SosAlert::query()->where('status', SosStatus::Open->value)->count(),
            'expiring' => Driver::query()->where('status', DriverStatus::Approved->value)
                ->whereBetween('license_expires_at', [today()->toDateString(), today()->addDays(30)->toDateString()])->count(),
            'recentRides' => Ride::query()->with(['guest', 'driver'])->latest('id')->limit(8)->get(),
        ]);
    }
}
