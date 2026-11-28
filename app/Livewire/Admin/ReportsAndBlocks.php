<?php

namespace App\Livewire\Admin;

use App\Enums\BlockType;
use App\Enums\ReportStatus;
use App\Livewire\Admin\Concerns\AdminPage;
use App\Models\AuditLog;
use App\Models\BlockedContact;
use App\Models\Report;
use App\Support\PhoneNumber;
use Illuminate\Validation\Rule;
use Livewire\Attributes\Layout;
use Livewire\Attributes\Title;
use Livewire\Attributes\Url;
use Livewire\Component;
use Livewire\WithPagination;

#[Layout('components.layouts.admin')]
#[Title('Reports & Blocks')]
class ReportsAndBlocks extends Component
{
    use AdminPage, WithPagination;

    #[Url(except: 'open')]
    public string $reportStatus = 'open';

    public string $blockType = 'phone';

    public string $blockValue = '';

    public string $blockReason = '';

    public ?int $blockDays = null; // null = permanent

    public function setReportStatus(int $id, string $status): void
    {
        $report = Report::query()->findOrFail($id);
        $report->update(['status' => ReportStatus::from($status), 'handled_by' => $this->admin()->id]);
        AuditLog::record('report.'.$status, $report);
    }

    public function prefillBlock(string $type, string $value): void
    {
        $this->blockType = $type;
        $this->blockValue = $value;
    }

    public function block(): void
    {
        $this->validate([
            'blockType' => ['required', Rule::enum(BlockType::class)],
            'blockValue' => ['required', 'string', 'max:64'],
            'blockReason' => ['required', 'string', 'min:3', 'max:255'],
            'blockDays' => ['nullable', 'integer', 'min:1', 'max:3650'],
        ]);

        $value = $this->blockType === 'phone' ? PhoneNumber::normalize($this->blockValue) : strtolower(trim($this->blockValue));
        if ($value === null) {
            $this->addError('blockValue', 'Enter a valid PH mobile number.');

            return;
        }

        $block = BlockedContact::query()->updateOrCreate(['type' => $this->blockType, 'value' => $value], [
            'reason' => $this->blockReason,
            'blocked_by' => $this->admin()->id,
            'expires_at' => $this->blockDays ? now()->addDays($this->blockDays) : null,
        ]);
        AuditLog::record('contact.blocked', $block, ['type' => $this->blockType, 'value' => $value, 'days' => $this->blockDays]);

        $this->reset('blockValue', 'blockReason', 'blockDays');
        session()->flash('status', 'Blocked.');
    }

    public function unblock(int $id): void
    {
        $block = BlockedContact::query()->findOrFail($id);
        AuditLog::record('contact.unblocked', $block, ['type' => $block->type->value, 'value' => $block->value]);
        $block->delete();
    }

    public function render()
    {
        return view('livewire.admin.reports-and-blocks', [
            'reports' => Report::query()->with(['ride.guest', 'ride.driver'])
                ->when($this->reportStatus !== 'all', fn ($q) => $q->where('status', $this->reportStatus))
                ->latest('id')->paginate(20),
            'blocks' => BlockedContact::query()->with('blocker')->latest('id')->get(),
        ]);
    }
}
