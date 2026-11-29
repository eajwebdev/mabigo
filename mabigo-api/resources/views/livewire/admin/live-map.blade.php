<div>
    <x-admin.page-header title="Live Map" subtitle="Every online driver, updated in real time. Tap a driver to see details or follow them." />

    <div wire:ignore data-live-map data-endpoint="{{ route('admin.data.live') }}" data-detail-endpoint="{{ route('admin.data.live.driver', ['driver' => '__ID__']) }}" class="relative">
        <div class="mb-3 flex flex-wrap items-center gap-2">
            <select data-filter="vehicle" class="rounded-lg border-slate-300 text-sm" aria-label="Vehicle type">
                <option value="">All vehicles</option><option value="habal_habal">Habal-habal (H)</option><option value="pedicab">Pedicab (P)</option>
            </select>
            <select data-filter="state" class="rounded-lg border-slate-300 text-sm" aria-label="Status">
                <option value="">All statuses</option><option value="idle">Idle</option><option value="offered">Offered</option><option value="on_trip">On trip</option>
            </select>
            <select data-filter="barangay" class="rounded-lg border-slate-300 text-sm" aria-label="Home barangay">
                <option value="">All barangays</option>
                @foreach ($barangays as $b)<option value="{{ $b->id }}">{{ $b->name }}</option>@endforeach
            </select>
            <div class="ml-auto flex items-center gap-3 text-xs text-slate-brand">
                <span class="inline-flex items-center gap-1"><span class="size-3 rounded-full" style="background:#22C55E"></span>Idle</span>
                <span class="inline-flex items-center gap-1"><span class="size-3 rounded-full" style="background:#F59E0B"></span>Offered</span>
                <span class="inline-flex items-center gap-1"><span class="size-3 rounded-full" style="background:#D81B60"></span>On trip</span>
            </div>
        </div>

        <div class="relative overflow-hidden rounded-2xl border border-slate-200 bg-white shadow-sm">
            <div data-map class="h-[70vh] min-h-96 w-full"></div>
            <p data-count class="absolute bottom-3 left-3 z-[500] rounded-lg bg-white/95 px-3 py-1.5 text-xs font-medium shadow"></p>

            <aside data-panel class="absolute inset-x-3 bottom-3 z-[600] hidden max-h-[60%] overflow-y-auto rounded-2xl bg-white p-4 shadow-xl sm:inset-x-auto sm:bottom-auto sm:right-3 sm:top-3 sm:w-80" aria-live="polite">
                <div class="flex items-start justify-between gap-2">
                    <div>
                        <p data-p-name class="font-semibold"></p>
                        <p class="mt-1 flex items-center gap-2 text-xs"><span data-p-state class="rounded-full px-2 py-0.5 font-semibold text-white"></span><span class="text-slate-brand">updated <span data-p-updated></span></span></p>
                    </div>
                    <button type="button" data-close class="flex size-10 items-center justify-center rounded-lg text-slate-brand hover:bg-slate-100" aria-label="Close">✕</button>
                </div>
                <button type="button" data-follow class="mt-3 w-full rounded-lg border border-pink px-3 py-2.5 text-sm font-semibold text-pink">Follow</button>
                <div data-p-body class="mt-3"></div>
            </aside>
        </div>
    </div>
</div>
