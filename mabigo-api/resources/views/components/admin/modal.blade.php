@props(['show', 'title', 'maxWidth' => 'max-w-lg'])
{{-- Usage: <x-admin.modal show="confirming" title="..."> ... </x-admin.modal>, where `confirming` is a Livewire property --}}
<div x-data="{ open: @entangle($show).live }" x-show="open" x-cloak class="fixed inset-0 z-50 flex items-end justify-center p-4 sm:items-center" role="dialog" aria-modal="true" aria-label="{{ $title }}" @keydown.escape.window="open = false">
    <div class="fixed inset-0 bg-navy/60" @click="open = false"></div>
    <div class="relative max-h-[90vh] w-full overflow-y-auto rounded-2xl bg-white p-6 shadow-pop {{ $maxWidth }}" x-trap.noscroll="open">
        <div class="flex items-start justify-between gap-4">
            <h3 class="text-lg font-semibold">{{ $title }}</h3>
            <button type="button" class="icon-btn -mr-2 -mt-2" @click="open = false" aria-label="Close"><x-icon name="x" /></button>
        </div>
        <div class="mt-2">{{ $slot }}</div>
    </div>
</div>
