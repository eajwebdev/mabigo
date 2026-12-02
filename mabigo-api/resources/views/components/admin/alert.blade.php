@props(['tone' => 'info', 'icon' => null])
@php
    [$classes, $default] = [
        'error' => ['border-red-200 bg-red-50 text-red-900', 'alert'],
        'warning' => ['border-amber-200 bg-amber-50 text-amber-950', 'alert'],
        'success' => ['border-green-200 bg-green-50 text-green-900', 'check-circle'],
        'info' => ['border-line bg-slate-50 text-navy', 'info'],
    ][$tone];
@endphp
<div {{ $attributes->merge(['class' => "mb-5 flex items-start gap-3 rounded-2xl border px-4 py-3 text-sm {$classes}", 'role' => $tone === 'error' ? 'alert' : 'status']) }}>
    <x-icon :name="$icon ?? $default" class="mt-0.5 size-5" /><div class="min-w-0 flex-1">{{ $slot }}</div>
</div>
