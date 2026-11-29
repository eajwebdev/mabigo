<?php

namespace App\Livewire\Admin\Rides;

use App\Models\Ride;
use Livewire\Attributes\Layout;
use Livewire\Attributes\Title;
use Livewire\Component;

#[Layout('components.layouts.admin')]
#[Title('Ride')]
class Show extends Component
{
    public Ride $ride;

    public function render()
    {
        $ride = $this->ride->fresh(['guest', 'driver.user', 'rating', 'reports', 'sosAlerts', 'dropoffBarangay', 'dropoffPlace', 'offers.driver']);
        $breadcrumb = $ride->locations()->get(['location', 'recorded_at'])->map(fn ($l) => $l->location->toArray())->all();

        $timeline = collect([
            ['Requested', $ride->created_at],
            ['Accepted', $ride->accepted_at],
            ['Driver arrived', $ride->arrived_at],
            ['Trip started', $ride->started_at],
            ['Completed', $ride->completed_at],
            ['Cancelled'.($ride->cancelled_by ? ' by '.$ride->cancelled_by->value : ''), $ride->cancelled_at],
        ])->filter(fn ($row) => $row[1] !== null)->values();

        $markers = [
            ['lat' => $ride->pickup->lat, 'lng' => $ride->pickup->lng, 'color' => '#22C55E', 'title' => 'Pickup'],
            ['lat' => $ride->dropoff->lat, 'lng' => $ride->dropoff->lng, 'color' => '#D81B60', 'title' => 'Drop-off'],
        ];

        return view('livewire.admin.rides.show', [
            'r' => $ride,
            'timeline' => $timeline,
            'mapJson' => json_encode(['lines' => [['points' => $breadcrumb, 'color' => '#D81B60']], 'markers' => $markers]),
        ]);
    }
}
