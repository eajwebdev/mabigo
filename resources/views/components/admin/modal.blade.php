@props(['show', 'title', 'maxWidth' => 'max-w-lg'])
{{-- Usage: <x-admin.modal show="confirming" title="..."> ... </x-admin.modal>, where `confirming` is a Livewire property --}}
<div x-data="{ open: @entangle($show).live }" x-show="open" x-cloak class="fixed inset-0 z-50 flex items-end justify-center p-4 sm:items-center" role="dialog" aria-modal="true" @keydown.escape.window="open = false">
    <div class="fixed inset-0 bg-navy/60" @click="open = false"></div>
    <div class="relative w-full {{ $maxWidth }} rounded-2xl bg-white p-6 shadow-xl">
        <h3 class="text-lg font-semibold">{{ $title }}</h3>
        <div class="mt-3">{{ $slot }}</div>
    </div>
</div>
