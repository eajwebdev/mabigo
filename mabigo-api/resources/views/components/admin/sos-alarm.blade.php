<div id="sos-alarm" class="fixed inset-x-0 top-0 z-[60] hidden" role="alert">
    <div class="mx-auto flex max-w-3xl items-center gap-3 rounded-b-2xl bg-red-600 px-5 py-3 text-white shadow-xl">
        <svg class="size-6 shrink-0 animate-pulse" fill="none" stroke="currentColor" stroke-width="2" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" d="M12 9v4m0 4h.01M10.3 3.9L1.8 18a2 2 0 001.7 3h17a2 2 0 001.7-3L13.7 3.9a2 2 0 00-3.4 0z"/></svg>
        <p class="flex-1 font-semibold" data-text>SOS</p>
        <a href="{{ route('admin.sos') }}" class="rounded-lg bg-white px-3 py-2 text-sm font-bold text-red-700">Open SOS</a>
        <button type="button" class="px-2 text-white/80 hover:text-white" onclick="this.closest('#sos-alarm').classList.add('hidden')" aria-label="Dismiss">✕</button>
    </div>
</div>
