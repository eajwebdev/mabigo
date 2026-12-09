<div>
    <x-admin.page-header title="App Updates" subtitle="Upload a new APK here. Phones with an older version are asked to update before they can use the app. Every version is kept below for tracing." />

    <div class="grid items-start gap-5 xl:grid-cols-3">
        <div class="space-y-5 xl:col-span-2">
            @foreach ($apps as $key => $a)
                <x-admin.card :title="$a['meta']['name']" :icon="$key === 'driver' ? 'motorbike' : 'smartphone'" :padding="false" wire:key="app-{{ $key }}">
                    <div class="flex flex-wrap items-center gap-x-6 gap-y-2 border-b border-line px-5 py-4 text-sm">
                        @if ($a['current'])
                            <p><span class="text-ink-soft">On the website:</span> <strong>{{ $a['current']['version'] }}</strong> <span class="text-ink-soft">(code {{ $a['current']['version_code'] }})</span></p>
                            <p><span class="text-ink-soft">Must update if older than:</span> <strong>{{ $a['min'] > 0 ? 'code '.$a['min'] : 'nothing required' }}</strong></p>
                            <a href="{{ route('download', $key) }}" class="link">Public download link</a>
                        @else
                            <p class="font-semibold text-amber-900">Not published yet: the website shows "Not yet available".</p>
                        @endif
                    </div>
                    <div class="overflow-x-auto">
                        <table class="data-table stack">
                            <thead><tr><th>Version</th><th>Published</th><th class="text-right">Size</th><th class="text-right">Downloads</th><th>Update</th><th><span class="sr-only">Actions</span></th></tr></thead>
                            <tbody>
                                @forelse ($a['releases'] as $r)
                                    @php $isCurrent = $a['current'] && $a['current']['id'] === $r->id; @endphp
                                    <tr wire:key="rel-{{ $r->id }}" @class(['bg-green-50/60' => $isCurrent, 'text-slate-500' => $r->isWithdrawn()])>
                                        <td class="lead">
                                            <span class="font-semibold">{{ $r->version_name }}</span> <span class="text-xs text-ink-soft">code {{ $r->version_code }}</span>
                                            @if ($isCurrent)<span class="ml-1 rounded-full bg-green-100 px-2 py-0.5 text-xs font-semibold text-green-800">Current</span>@endif
                                            @if ($r->isWithdrawn())<span class="ml-1 rounded-full bg-slate-200 px-2 py-0.5 text-xs font-semibold">Withdrawn</span>@endif
                                            @if ($r->notes)<span class="mt-0.5 block text-xs text-ink-soft">{{ $r->notes }}</span>@endif
                                            <details class="mt-0.5 text-xs text-ink-soft"><summary class="cursor-pointer">SHA-256</summary><code class="break-all">{{ $r->sha256 }}</code></details>
                                        </td>
                                        <td data-label="Published" class="whitespace-nowrap">{{ $r->created_at->format('M j, Y g:i A') }}<span class="block text-xs text-ink-soft">{{ $r->uploader?->name ?? 'command line' }}</span></td>
                                        <td data-label="Size" class="text-right tabular-nums">{{ number_format($r->size / 1048576, 1) }} MB</td>
                                        <td data-label="Downloads" class="text-right tabular-nums">{{ number_format($r->download_count) }}</td>
                                        <td data-label="Update">
                                            <button type="button" wire:click="toggleRequired({{ $r->id }})" title="Click to change"
                                                    class="rounded-full px-2.5 py-1 text-xs font-semibold {{ $r->is_required ? 'bg-pink/10 text-pink-dark' : 'bg-slate-100 text-slate-700' }}">{{ $r->is_required ? 'Required' : 'Optional' }}</button>
                                        </td>
                                        <td>
                                            <span class="flex justify-end gap-1">
                                                <button type="button" wire:click="download({{ $r->id }})" class="icon-btn" title="Download this version" aria-label="Download {{ $r->version_name }}"><x-icon name="download" class="size-4.5" /></button>
                                                @if ($r->isWithdrawn())
                                                    <button type="button" wire:click="restore({{ $r->id }})" class="icon-btn" title="Offer again" aria-label="Restore {{ $r->version_name }}"><x-icon name="rotate" class="size-4.5" /></button>
                                                @else
                                                    <button type="button" wire:click="withdraw({{ $r->id }})" wire:confirm="Withdraw {{ $r->version_name }}? The previous version becomes the download again. The file is kept." class="icon-btn hover:text-red-700" title="Withdraw (bad build)" aria-label="Withdraw {{ $r->version_name }}"><x-icon name="ban" class="size-4.5" /></button>
                                                @endif
                                            </span>
                                        </td>
                                    </tr>
                                @empty
                                    <tr><td colspan="6"><x-admin.empty icon="download" title="No versions yet" text="Upload the first release APK on the right." class="w-full" /></td></tr>
                                @endforelse
                            </tbody>
                        </table>
                    </div>
                </x-admin.card>
            @endforeach
        </div>

        <x-admin.card title="Upload a new version" icon="plus">
            <form wire:submit="upload" class="space-y-4">
                <x-admin.select label="App" name="app" wire:model="app">
                    @foreach ($apps as $key => $a)<option value="{{ $key }}">{{ $a['meta']['name'] }}</option>@endforeach
                </x-admin.select>
                <div x-data="{ progress: 0, busy: false }" x-on:livewire-upload-start="busy = true" x-on:livewire-upload-finish="busy = false" x-on:livewire-upload-error="busy = false" x-on:livewire-upload-progress="progress = $event.detail.progress">
                    <label for="apk" class="block text-sm font-medium">Release APK</label>
                    <input id="apk" type="file" accept=".apk,application/vnd.android.package-archive" wire:model="apk" class="field mt-1.5">
                    <div x-show="busy" x-cloak class="mt-2 h-2 overflow-hidden rounded-full bg-slate-200"><div class="h-full bg-pink transition-all" :style="`width: ${progress}%`"></div></div>
                    <p class="mt-1.5 text-xs text-ink-soft">The version is read from the file. It must be signed with the MabiGo release key and newer than every earlier upload.</p>
                    @error('apk') <p class="mt-1.5 flex items-start gap-1.5 text-sm text-red-700" role="alert"><x-icon name="alert" class="size-4 shrink-0" /><span class="whitespace-pre-line">{{ $message }}</span></p> @enderror
                </div>
                <div>
                    <label for="notes" class="block text-sm font-medium">What's new <span class="font-normal text-ink-soft">(optional, shown to users)</span></label>
                    <textarea id="notes" wire:model="notes" rows="3" maxlength="500" class="field mt-1.5" placeholder="e.g. Faster map, fixes the SOS button"></textarea>
                </div>
                <label class="flex items-start gap-3 rounded-xl border border-line px-4 py-3 text-sm">
                    <input type="checkbox" wire:model="required" class="check mt-0.5">
                    <span><span class="block font-medium">Users must update before they can use the app</span><span class="text-xs text-ink-soft">Turn off only for small changes: older apps then show an "Update available" message they can skip.</span></span>
                </label>
                <x-admin.button type="submit" icon="download" class="w-full" wire:loading.attr="disabled" wire:target="apk,upload">
                    <span wire:loading.remove wire:target="upload">Publish this version</span><span wire:loading wire:target="upload">Checking and publishing…</span>
                </x-admin.button>
            </form>
        </x-admin.card>
    </div>
</div>
