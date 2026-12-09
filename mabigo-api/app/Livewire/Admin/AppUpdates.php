<?php

namespace App\Livewire\Admin;

use App\Livewire\Admin\Concerns\AdminPage;
use App\Models\AppRelease;
use App\Models\AuditLog;
use App\Support\AppDownloads;
use Illuminate\Validation\Rule;
use Livewire\Attributes\Layout;
use Livewire\Attributes\Title;
use Livewire\Component;
use Livewire\Features\SupportFileUploads\TemporaryUploadedFile;
use Livewire\WithFileUploads;
use RuntimeException;
use Symfony\Component\HttpFoundation\StreamedResponse;

/**
 * Upload a new APK; every older version stays listed for tracing. The newest one that is not
 * withdrawn is on the landing page, and apps older than the newest "required" one must update.
 */
#[Layout('components.layouts.admin')]
#[Title('App Updates')]
class AppUpdates extends Component
{
    use AdminPage;
    use WithFileUploads;

    public string $app = 'passenger';

    /** @var TemporaryUploadedFile|null */
    public $apk = null;

    public string $notes = '';

    public bool $required = true;

    public function upload(): void
    {
        $this->validate([
            'app' => ['required', Rule::in(array_keys(AppDownloads::APPS))],
            'apk' => ['required', 'file', 'max:153600'],
            'notes' => ['nullable', 'string', 'max:500'],
        ], ['apk.required' => 'Choose the release APK file.', 'apk.max' => 'The file is larger than 150 MB.']);

        if (strtolower($this->apk->getClientOriginalExtension()) !== 'apk') {
            $this->addError('apk', 'Choose an .apk file (app-'.$this->app.'-release.apk).');

            return;
        }

        try {
            $release = AppDownloads::publish($this->app, $this->apk->getRealPath(), null, $this->required, $this->notes, $this->admin()->id);
        } catch (RuntimeException $e) {
            $this->addError('apk', $e->getMessage());

            return;
        } finally {
            $this->apk?->delete();
        }

        AuditLog::record('apk.published', $release, ['app' => $release->app, 'version' => $release->version_name, 'version_code' => $release->version_code, 'required' => $release->is_required, 'sha256' => $release->sha256]);

        $this->reset('apk', 'notes');
        $this->required = true;
        session()->flash('status', AppDownloads::APPS[$release->app]['name']." {$release->version_name} is published. ".($release->is_required ? 'Older apps must update before they can be used.' : 'Older apps are offered the update.'));
    }

    /** Pull a bad build back: the previous version becomes the download again. The file is kept. */
    public function withdraw(int $id): void
    {
        $release = AppRelease::query()->findOrFail($id);
        $release->update(['withdrawn_at' => now()]);
        AppDownloads::flush();
        AuditLog::record('apk.withdrawn', $release, ['app' => $release->app, 'version' => $release->version_name]);
        session()->flash('status', "Version {$release->version_name} withdrawn.");
    }

    public function restore(int $id): void
    {
        $release = AppRelease::query()->findOrFail($id);
        $release->update(['withdrawn_at' => null]);
        AppDownloads::flush();
        AuditLog::record('apk.restored', $release, ['app' => $release->app, 'version' => $release->version_name]);
        session()->flash('status', "Version {$release->version_name} is offered again.");
    }

    public function toggleRequired(int $id): void
    {
        $release = AppRelease::query()->findOrFail($id);
        $release->update(['is_required' => ! $release->is_required]);
        AppDownloads::flush();
        AuditLog::record('apk.required_changed', $release, ['app' => $release->app, 'version' => $release->version_name, 'required' => $release->is_required]);
    }

    /** Any stored version, for tracing (admins only). */
    public function download(int $id): StreamedResponse
    {
        $release = AppRelease::query()->findOrFail($id);
        abort_unless(AppDownloads::disk()->exists($release->path), 404);

        return AppDownloads::disk()->download($release->path, $release->filename, ['Content-Type' => 'application/vnd.android.package-archive']);
    }

    public function render()
    {
        $releases = AppRelease::query()->with('uploader')->orderByDesc('version_code')->get()->groupBy('app');

        return view('livewire.admin.app-updates', [
            'apps' => collect(AppDownloads::APPS)->map(fn ($meta, $key) => [
                'meta' => $meta,
                'current' => AppDownloads::current($key),
                'min' => AppDownloads::minRequiredCode($key),
                'releases' => $releases->get($key, collect()),
            ]),
        ]);
    }
}
