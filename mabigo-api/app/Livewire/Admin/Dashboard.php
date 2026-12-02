<?php

namespace App\Livewire\Admin;

use App\Enums\DriverStatus;
use App\Enums\RideStatus;
use App\Enums\SosStatus;
use App\Models\Driver;
use App\Models\Ride;
use App\Models\SosAlert;
use App\Support\LguSetup;
use Illuminate\Support\Carbon;
use Livewire\Attributes\Layout;
use Livewire\Attributes\Title;
use Livewire\Component;

#[Layout('components.layouts.admin')]
#[Title('Dashboard')]
class Dashboard extends Component
{
    private const CHART_DAYS = 14;

    public function render()
    {
        return view('livewire.admin.dashboard', [
            'pending' => Driver::query()->where('status', DriverStatus::Pending->value)->count(),
            'approved' => Driver::query()->where('status', DriverStatus::Approved->value)->count(),
            'online' => Driver::query()->where('is_online', true)->count(),
            'ridesToday' => Ride::query()->whereDate('created_at', today())->count(),
            'activeRides' => Ride::query()->whereIn('status', RideStatus::activeValues())->count(),
            'openSos' => SosAlert::query()->where('status', SosStatus::Open->value)->count(),
            'expiring' => Driver::query()->where('status', DriverStatus::Approved->value)
                ->whereBetween('license_expires_at', [today()->toDateString(), today()->addDays(30)->toDateString()])->count(),
            'recentRides' => Ride::query()->with(['guest', 'driver'])->latest('id')->limit(7)->get(),
            'queue' => Driver::query()->where('status', DriverStatus::Pending->value)->orderBy('submitted_at')->limit(6)->get(),
            'days' => $this->ridesPerDay(),
            'setup' => LguSetup::items(),
        ]);
    }

    /** @return list<array{date: Carbon, completed: int, other: int}> finished rides per day, oldest first */
    private function ridesPerDay(): array
    {
        $from = today()->subDays(self::CHART_DAYS - 1);

        $rows = Ride::query()->toBase()
            ->where('created_at', '>=', $from)
            ->whereNotIn('status', RideStatus::activeValues())
            ->selectRaw('DATE(created_at) as day, SUM(status = ?) as completed, COUNT(*) as total', [RideStatus::Completed->value])
            ->groupByRaw('DATE(created_at)')
            ->get()->keyBy('day');

        return array_map(function (int $i) use ($from, $rows) {
            $date = $from->copy()->addDays($i);
            $row = $rows->get($date->toDateString());
            $completed = (int) ($row->completed ?? 0);

            return ['date' => $date, 'completed' => $completed, 'other' => (int) ($row->total ?? 0) - $completed];
        }, range(0, self::CHART_DAYS - 1));
    }
}
