<?php

namespace App\Livewire\Admin\Approvals;

use App\Enums\DocumentType;
use App\Livewire\Admin\Concerns\AdminPage;
use App\Models\AuditLog;
use App\Models\Driver;
use App\Models\DriverDocument;
use App\Services\DriverApprovalService;
use Livewire\Attributes\Layout;
use Livewire\Attributes\Title;
use Livewire\Component;

/**
 * Review one driver: all documents side by side with the typed data next to
 * the matching photo, per-document accept/reject, then Approve / Ask to
 * resubmit / Reject with a confirmation step.
 */
#[Layout('components.layouts.admin')]
#[Title('Review driver')]
class Review extends Component
{
    use AdminPage;

    public Driver $driver;

    /** @var array<string, string> document type => reject reason being typed */
    public array $rejectReasons = [];

    public ?string $confirming = null; // approve | resubmit | reject

    public bool $confirmOpen = false;

    public string $actionReason = '';

    public const QUICK_REASONS = ['Blurry', 'Expired', 'Name does not match', 'Plate not visible', 'Face not visible', 'Wrong document'];

    /** Only the reasons that make sense for this photo, so staff are not choosing from noise. */
    public static function reasonsFor(DocumentType $type): array
    {
        return match ($type) {
            DocumentType::LicenseFront => ['Blurry', 'Expired', 'Name does not match', 'Cut off', 'Wrong document'],
            DocumentType::LicenseBack => ['Blurry', 'Cut off', 'Wrong document'],
            DocumentType::SelfieWithLicense => ['Face not visible', 'License not readable', 'Not the same person', 'Blurry'],
            DocumentType::ProfilePhoto => ['Face not visible', 'Not the same person', 'Blurry'],
            DocumentType::VehiclePhoto => ['Plate not visible', 'Plate does not match', 'Blurry', 'Wrong vehicle'],
            DocumentType::OrCr => ['Blurry', 'Expired', 'Plate does not match', 'Wrong document'],
            DocumentType::LguPermit => ['Blurry', 'Expired', 'Number does not match', 'Wrong document'],
        };
    }

    public function mount(Driver $driver): void
    {
        $this->driver = $driver->load(['user', 'barangay', 'statusLogs.changer']);
        AuditLog::record('driver.review_opened', $driver);
    }

    public function acceptDocument(string $type, DriverApprovalService $approvals): void
    {
        $doc = $this->document($type);
        $this->attempt(fn () => $approvals->acceptDocument($doc, $this->admin()));
        unset($this->rejectReasons[$type]);
    }

    public function rejectDocument(string $type, DriverApprovalService $approvals): void
    {
        $doc = $this->document($type);
        $reason = trim($this->rejectReasons[$type] ?? '');

        if ($reason === '') {
            $this->addError('reject.'.$type, 'Type or pick a reason first.');

            return;
        }

        $this->attempt(fn () => $approvals->rejectDocument($doc, $this->admin(), $reason));
    }

    public function quickReason(string $type, string $reason): void
    {
        $this->rejectReasons[$type] = $reason;
    }

    public function openConfirm(string $action): void
    {
        $this->resetErrorBag();
        $this->confirming = in_array($action, ['approve', 'resubmit', 'reject'], true) ? $action : null;
        $this->actionReason = '';
        $this->confirmOpen = $this->confirming !== null;
    }

    public function confirm(DriverApprovalService $approvals)
    {
        $admin = $this->admin();
        $driver = $this->driver->fresh();

        $ok = match ($this->confirming) {
            'approve' => $this->attempt(fn () => $approvals->approve($driver, $admin), $driver->displayName().' is approved. The driver was notified by SMS.'),
            'resubmit' => $this->attempt(fn () => $approvals->requestResubmit($driver, $admin, $this->actionReason), 'The driver was asked to re-upload the rejected documents.'),
            'reject' => $this->attempt(fn () => $approvals->reject($driver, $admin, $this->actionReason), 'The application was rejected.'),
            default => false,
        };

        $this->confirmOpen = false;

        if ($ok) {
            return $this->redirectRoute('admin.approvals', navigate: true);
        }

        return null;
    }

    private function document(string $type): DriverDocument
    {
        return $this->driver->documents()->where('type', DocumentType::from($type)->value)->firstOrFail();
    }

    public function render(DriverApprovalService $approvals)
    {
        $driver = $this->driver->fresh(['user', 'barangay', 'statusLogs.changer']);
        $documents = $driver->documents()->get()->keyBy(fn ($d) => $d->type->value);
        $types = collect(DocumentType::cases())
            ->filter(fn (DocumentType $t) => in_array($t, $driver->requiredDocumentTypes(), true) || $documents->has($t->value))
            ->values();

        $rejectedCount = $documents->filter(fn ($d) => $d->status->value === 'rejected')->count();

        return view('livewire.admin.approvals.review', [
            'd' => $driver,
            'documents' => $documents,
            'types' => $types,
            'blockers' => $approvals->approvalBlockers($driver),
            'rejectedCount' => $rejectedCount,
        ]);
    }
}
