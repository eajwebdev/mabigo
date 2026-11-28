<?php

namespace App\Livewire\Admin;

use App\Enums\SosStatus;
use App\Livewire\Admin\Concerns\AdminPage;
use App\Models\AuditLog;
use App\Models\SosAlert;
use Livewire\Attributes\Layout;
use Livewire\Attributes\On;
use Livewire\Attributes\Title;
use Livewire\Component;

#[Layout('components.layouts.admin')]
#[Title('SOS Alerts')]
class SosAlerts extends Component
{
    use AdminPage;

    public ?int $handling = null;

    public bool $handleOpen = false;

    public string $note = '';

    #[On('sos-raised')]
    public function refresh(): void {}

    public function startHandling(int $id): void
    {
        $this->handling = $id;
        $this->note = '';
        $this->handleOpen = true;
    }

    public function markHandled(): void
    {
        $this->validate(['note' => 'required|string|min:3|max:500'], ['note.required' => 'Please write what was done.']);

        $alert = SosAlert::query()->findOrFail($this->handling);
        $alert->update(['status' => SosStatus::Handled, 'handled_by' => $this->admin()->id, 'handled_note' => $this->note]);
        AuditLog::record('sos.handled', $alert, ['note' => $this->note]);

        $this->handleOpen = false;
        $this->handling = null;
        session()->flash('status', 'SOS marked as handled.');
    }

    public function render()
    {
        return view('livewire.admin.sos-alerts', [
            'open' => SosAlert::query()->with(['ride', 'guest', 'driver.user'])->where('status', SosStatus::Open->value)->latest('id')->get(),
            'handled' => SosAlert::query()->with(['ride', 'handler'])->where('status', SosStatus::Handled->value)->latest('updated_at')->limit(20)->get(),
        ]);
    }
}
