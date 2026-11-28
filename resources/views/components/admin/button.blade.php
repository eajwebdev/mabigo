@props(['variant' => 'primary', 'type' => 'button'])
@php
    $classes = match ($variant) {
        'primary' => 'bg-pink text-white hover:bg-pink-bright',
        'navy' => 'bg-navy text-white hover:bg-navy-deep',
        'danger' => 'bg-red-600 text-white hover:bg-red-700',
        'success' => 'bg-green-600 text-white hover:bg-green-700',
        'ghost' => 'bg-white text-navy ring-1 ring-slate-300 hover:bg-slate-50',
        default => 'bg-slate-100 text-navy hover:bg-slate-200',
    };
@endphp
<button type="{{ $type }}" {{ $attributes->merge(['class' => "inline-flex min-h-11 items-center justify-center gap-2 rounded-lg px-4 py-2 text-sm font-semibold transition focus:outline-none focus-visible:ring-2 focus-visible:ring-pink focus-visible:ring-offset-2 disabled:cursor-not-allowed disabled:opacity-50 {$classes}"]) }}>{{ $slot }}</button>
