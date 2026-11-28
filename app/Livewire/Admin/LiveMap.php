<?php

namespace App\Livewire\Admin;

use App\Models\Barangay;
use Livewire\Attributes\Layout;
use Livewire\Attributes\Title;
use Livewire\Component;

/** Live Map shell; markers are driven by resources/js/admin/live-map.js. */
#[Layout('components.layouts.admin')]
#[Title('Live Map')]
class LiveMap extends Component
{
    public function render()
    {
        return view('livewire.admin.live-map', [
            'barangays' => Barangay::query()->where('is_active', true)->orderBy('name')->get(['id', 'name']),
        ]);
    }
}
