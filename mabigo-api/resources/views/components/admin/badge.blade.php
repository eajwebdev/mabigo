@props(['status'])
@php
    $value = $status instanceof \BackedEnum ? $status->value : (string) $status;
    $label = $status instanceof \BackedEnum && method_exists($status, 'label') ? $status->label() : ucwords(str_replace('_', ' ', $value));
    [$classes, $dot] = match ($value) {
        'approved', 'accepted', 'completed', 'handled', 'resolved', 'idle' => ['bg-green-50 text-green-800 ring-green-600/20', 'bg-green-600'],
        'pending', 'searching', 'offered', 'open' => ['bg-amber-50 text-amber-900 ring-amber-600/25', 'bg-amber-500'],
        'resubmit', 'arrived', 'on_trip' => ['bg-pink/5 text-pink-dark ring-pink/20', 'bg-pink'],
        'rejected', 'suspended', 'cancelled', 'no_show', 'expired' => ['bg-red-50 text-red-800 ring-red-600/20', 'bg-red-600'],
        default => ['bg-slate-100 text-slate-700 ring-slate-500/20', 'bg-slate-500'],
    };
@endphp
<span {{ $attributes->merge(['class' => "inline-flex items-center gap-1.5 rounded-full px-2.5 py-1 text-xs font-semibold whitespace-nowrap ring-1 ring-inset {$classes}"]) }}><span class="size-1.5 rounded-full {{ $dot }}" aria-hidden="true"></span>{{ $label }}</span>
