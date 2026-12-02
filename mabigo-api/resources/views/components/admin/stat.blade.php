@props(['label', 'value', 'href' => null, 'tone' => 'navy', 'icon' => 'info', 'note' => null])
@php
    $chip = [
        'navy' => 'bg-navy/6 text-navy-deep', 'pink' => 'bg-pink/8 text-pink', 'green' => 'bg-green-50 text-green-700',
        'red' => 'bg-red-600 text-white', 'amber' => 'bg-amber-50 text-amber-700',
    ][$tone] ?? 'bg-navy/6 text-navy-deep';
    $tag = $href ? 'a' : 'div';
@endphp
<{{ $tag }} @if($href) href="{{ $href }}" wire:navigate @endif {{ $attributes->class(['block rounded-2xl border p-4 shadow-card transition-colors sm:p-5', 'border-red-300 bg-red-50' => $tone === 'red', 'border-line bg-white' => $tone !== 'red', 'hover:border-pink/50' => $href]) }}>
    <div class="flex items-start justify-between gap-2">
        <p class="text-sm font-medium text-ink-soft">{{ $label }}</p>
        <span class="flex size-10 shrink-0 items-center justify-center rounded-xl {{ $chip }}"><x-icon :name="$icon" /></span>
    </div>
    <p class="mt-1 text-3xl font-bold tracking-tight">{{ $value }}</p>
    @if ($note)<p class="mt-1 text-xs text-ink-soft">{{ $note }}</p>@endif
</{{ $tag }}>
