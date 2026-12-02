<div>
    <x-admin.page-header title="Live Map" subtitle="Every online driver, updated in real time. Tap a driver to see details or follow them." />

    <div wire:ignore data-live-map data-endpoint="{{ route('admin.data.live') }}" data-detail-endpoint="{{ route('admin.data.live.driver', ['driver' => '__ID__']) }}" class="overflow-hidden rounded-2xl border border-line bg-white shadow-card">
        <div class="flex flex-wrap items-center gap-3 border-b border-line p-3 sm:p-4">
            <select data-filter="vehicle" class="field w-full sm:w-48" aria-label="Vehicle type">
                <option value="">All vehicles</option><option value="habal_habal">Habal-habal (H)</option><option value="pedicab">Pedicab (P)</option>
            </select>
            <select data-filter="state" class="field w-full sm:w-44" aria-label="Status">
                <option value="">All statuses</option><option value="idle">Idle</option><option value="offered">Offered</option><option value="on_trip">On trip</option>
            </select>
            <select data-filter="barangay" class="field w-full sm:w-52" aria-label="Home barangay">
                <option value="">All barangays</option>
                @foreach ($barangays as $b)<option value="{{ $b->id }}">{{ $b->name }}</option>@endforeach
            </select>
            <div class="flex items-center gap-4 text-sm text-ink-soft lg:ml-auto">
                <span class="inline-flex items-center gap-1.5"><span class="size-3 rounded-full" style="background:#22C55E"></span>Idle</span>
                <span class="inline-flex items-center gap-1.5"><span class="size-3 rounded-full" style="background:#F59E0B"></span>Offered</span>
                <span class="inline-flex items-center gap-1.5"><span class="size-3 rounded-full" style="background:#D81B60"></span>On trip</span>
            </div>
        </div>

        <div class="relative">
            <div data-map class="h-[calc(100vh-19rem)] min-h-[28rem] w-full"></div>
            <p data-count class="absolute bottom-3 left-3 z-[500] rounded-xl bg-white px-3.5 py-2 text-sm font-semibold shadow-pop"></p>

            <aside data-panel class="absolute inset-x-3 bottom-3 z-[600] hidden max-h-[70%] overflow-y-auto rounded-2xl bg-white p-4 shadow-pop sm:inset-x-auto sm:bottom-auto sm:right-3 sm:top-3 sm:max-h-[calc(100%-1.5rem)] sm:w-80" aria-live="polite">
                <div class="flex items-start justify-between gap-2">
                    <div class="min-w-0">
                        <p data-p-name class="truncate text-lg font-semibold"></p>
                        <p class="mt-1 flex items-center gap-2 text-xs"><span data-p-state class="rounded-full px-2.5 py-1 font-semibold text-white"></span><span class="text-ink-soft">updated <span data-p-updated></span></span></p>
                    </div>
                    <button type="button" data-close class="icon-btn -mr-1 -mt-1" aria-label="Close"><x-icon name="x" /></button>
                </div>
                <button type="button" data-follow class="btn mt-3 w-full border border-pink text-pink">Follow</button>
                <div data-p-body class="mt-4"></div>
            </aside>
        </div>
    </div>
</div>
