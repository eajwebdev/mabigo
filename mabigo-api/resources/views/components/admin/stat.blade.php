@props(['label', 'value', 'href' => null, 'tone' => 'navy'])
@php $color = ['navy' => 'text-navy', 'pink' => 'text-pink', 'green' => 'text-green-600', 'red' => 'text-red-600', 'amber' => 'text-amber-600'][$tone] ?? 'text-navy'; @endphp
<a @if($href) href="{{ $href }}" wire:navigate @endif class="block rounded-2xl border border-slate-200 bg-white p-5 shadow-sm transition hover:border-pink/40">
    <p class="text-sm text-slate-brand">{{ $label }}</p>
    <p class="mt-1 text-3xl font-bold {{ $color }}">{{ $value }}</p>
</a>
