<?php

use App\Enums\DocumentStatus;
use App\Enums\DocumentType;
use App\Enums\DriverStatus;
use App\Jobs\SendPush;
use App\Jobs\SendSms;
use App\Livewire\Admin\Approvals\Review;
use App\Livewire\Admin\Drivers\Show;
use App\Models\AuditLog;
use App\Models\Driver;
use App\Models\DriverDocument;
use App\Models\DriverStatusLog;
use App\Models\User;
use Illuminate\Support\Facades\Bus;
use Illuminate\Support\Facades\Storage;
use Livewire\Livewire;

beforeEach(function () {
    $this->withoutVite();
    Storage::fake('documents');
    $this->admin = User::factory()->admin()->create();
    $this->actingAs($this->admin);
});

function pendingDriverWithDocs(array $attrs = [], DocumentStatus $status = DocumentStatus::Pending): Driver
{
    $driver = Driver::factory()->pending()->habalHabal()->create($attrs);
    $driver->user->update(['fcm_token' => 'test-fcm-token']);
    foreach (DocumentType::requiredFor($driver->vehicle_type, false) as $type) {
        Storage::disk('documents')->put("drivers/{$driver->id}/{$type->value}.jpg", 'img');
        DriverDocument::factory()->for($driver)->type($type)->state(['status' => $status, 'path' => "drivers/{$driver->id}/{$type->value}.jpg"])->create();
    }

    return $driver;
}

it('approves a pending driver end to end and tells the driver by SMS and push', function () {
    Bus::fake([SendSms::class, SendPush::class]);
    $driver = pendingDriverWithDocs();

    $page = Livewire::test(Review::class, ['driver' => $driver]);
    foreach (DocumentType::requiredFor($driver->vehicle_type, false) as $type) {
        $page->call('acceptDocument', $type->value);
    }

    $page->call('openConfirm', 'approve')->assertSet('confirmOpen', true)
        ->call('confirm')
        ->assertHasNoErrors()
        ->assertRedirect(route('admin.approvals'));

    $driver->refresh();
    expect($driver->status)->toBe(DriverStatus::Approved)
        ->and($driver->approved_by)->toBe($this->admin->id)
        ->and(DriverStatusLog::query()->where('driver_id', $driver->id)->where('to_status', 'approved')->where('changed_by', $this->admin->id)->exists())->toBeTrue()
        ->and(AuditLog::query()->where('action', 'driver.approved')->where('subject_id', $driver->id)->exists())->toBeTrue()
        ->and(AuditLog::query()->where('action', 'document.accepted')->count())->toBe(count(DocumentType::requiredFor($driver->vehicle_type, false)));

    Bus::assertDispatched(SendSms::class, fn (SendSms $j) => $j->phone === $driver->user->phone && str_contains($j->message, 'approved'));
    Bus::assertDispatched(SendPush::class, fn (SendPush $j) => $j->token === 'test-fcm-token' && $j->data['status'] === 'approved');
});

it('blocks approval while a document is not accepted', function () {
    $driver = pendingDriverWithDocs();
    $driver->documents()->where('type', 'license_back')->first()->update(['status' => DocumentStatus::Pending]);
    $driver->documents()->where('type', '!=', 'license_back')->update(['status' => DocumentStatus::Accepted->value]);

    Livewire::test(Review::class, ['driver' => $driver])
        ->assertSee('Before you can approve')
        ->assertSee('License back is not accepted yet.')
        ->call('openConfirm', 'approve')->call('confirm')
        ->assertHasErrors('action');

    expect($driver->fresh()->status)->toBe(DriverStatus::Pending);
});

it('blocks approval when the license is expired', function () {
    $driver = pendingDriverWithDocs(['license_expires_at' => now()->subDay()->toDateString()], DocumentStatus::Accepted);

    Livewire::test(Review::class, ['driver' => $driver])
        ->assertSee('expired')
        ->call('openConfirm', 'approve')->call('confirm')
        ->assertHasErrors('action');

    expect($driver->fresh()->status)->toBe(DriverStatus::Pending);
});

it('needs a reason to reject a document and lists it in the resubmit request', function () {
    Bus::fake();
    $driver = pendingDriverWithDocs();

    Livewire::test(Review::class, ['driver' => $driver])
        ->call('rejectDocument', 'license_back')->assertHasErrors('reject.license_back')
        ->call('quickReason', 'license_back', 'Blurry')
        ->call('rejectDocument', 'license_back')->assertHasNoErrors()
        ->call('openConfirm', 'resubmit')->call('confirm')
        ->assertRedirect(route('admin.approvals'));

    $driver->refresh();
    expect($driver->status)->toBe(DriverStatus::Resubmit)
        ->and($driver->status_reason)->toBe('Please re-upload: License back (Blurry)')
        ->and($driver->documents()->where('type', 'license_back')->first()->reject_reason)->toBe('Blurry');
});

it('does not allow resubmit without a rejected document', function () {
    $driver = pendingDriverWithDocs();

    Livewire::test(Review::class, ['driver' => $driver])
        ->call('openConfirm', 'resubmit')->call('confirm')
        ->assertHasErrors('action');
});

it('requires a reason to reject the application', function () {
    Bus::fake();
    $driver = pendingDriverWithDocs();

    Livewire::test(Review::class, ['driver' => $driver])
        ->call('openConfirm', 'reject')->set('actionReason', '')->call('confirm')->assertHasErrors('action');

    Livewire::test(Review::class, ['driver' => $driver])
        ->call('openConfirm', 'reject')->set('actionReason', 'Fake license')->call('confirm')->assertRedirect(route('admin.approvals'));

    expect($driver->fresh()->status)->toBe(DriverStatus::Rejected)
        ->and($driver->fresh()->status_reason)->toBe('Fake license');
});

it('suspends, reinstates and forces a driver offline with audit logs', function () {
    Bus::fake();
    $driver = Driver::factory()->approved()->online()->create();

    Livewire::test(Show::class, ['driver' => $driver])->call('forceOffline');
    expect($driver->fresh()->is_online)->toBeFalse();

    Livewire::test(Show::class, ['driver' => $driver])->set('suspendReason', '')->call('suspend')->assertHasErrors('suspendReason');
    Livewire::test(Show::class, ['driver' => $driver])->set('suspendReason', 'Overcharging')->call('suspend');
    expect($driver->fresh()->status)->toBe(DriverStatus::Suspended);

    Livewire::test(Show::class, ['driver' => $driver])->call('reinstate');
    expect($driver->fresh()->status)->toBe(DriverStatus::Approved)
        ->and(AuditLog::query()->whereIn('action', ['driver.forced_offline', 'driver.suspended', 'driver.reinstated'])->count())->toBe(3);
});

it('will not reinstate a driver whose license expired', function () {
    $driver = Driver::factory()->suspended()->expiredLicense()->create();

    Livewire::test(Show::class, ['driver' => $driver])->call('reinstate')->assertHasErrors('action');
    expect($driver->fresh()->status)->toBe(DriverStatus::Suspended);
});

it('streams documents only to admins with a valid signed link', function () {
    $driver = pendingDriverWithDocs();
    $doc = $driver->documents()->first();

    $this->get($doc->signedUrl())->assertOk();
    $this->get('/admin/documents/'.$doc->path)->assertForbidden();

    $this->actingAs($driver->user)->get($doc->signedUrl())->assertRedirect('/admin/login');
});
