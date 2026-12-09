<div id="sos-alarm" class="fixed inset-x-0 top-0 z-[60] hidden p-3" role="alert" data-poll-endpoint="{{ route('admin.data.sos') }}">
    <div class="on-navy mx-auto flex max-w-3xl flex-wrap items-center gap-3 rounded-2xl bg-red-700 px-5 py-3 text-white shadow-pop">
        <span class="relative flex size-10 items-center justify-center rounded-full bg-white/15"><span class="pulse-ring absolute inset-0 rounded-full bg-white/40"></span><x-icon name="siren" /></span>
        <p class="min-w-0 flex-1 font-semibold" data-text>SOS</p>
        <a href="{{ route('admin.sos') }}" class="inline-flex min-h-11 items-center rounded-xl bg-white px-4 text-sm font-bold text-red-800 hover:bg-red-50">Open SOS</a>
        <button type="button" class="flex size-11 items-center justify-center rounded-xl text-white hover:bg-white/15" onclick="this.closest('#sos-alarm').classList.add('hidden')" aria-label="Dismiss"><x-icon name="x" /></button>
    </div>
</div>
