@props(['status'])
@php
    $value = $status instanceof \BackedEnum ? $status->value : (string) $status;
    $label = $status instanceof \BackedEnum && method_exists($status, 'label') ? $status->label() : ucwords(str_replace('_', ' ', $value));
    $classes = match ($value) {
        'approved', 'accepted', 'completed', 'handled', 'resolved', 'idle' => 'bg-green-100 text-green-800',
        'pending', 'searching', 'offered', 'open' => 'bg-amber-100 text-amber-800',
        'resubmit', 'arrived', 'on_trip' => 'bg-pink/10 text-pink',
        'rejected', 'suspended', 'cancelled', 'no_show', 'expired' => 'bg-red-100 text-red-800',
        default => 'bg-slate-100 text-slate-700',
    };
@endphp
<span {{ $attributes->merge(['class' => "inline-flex items-center rounded-full px-2.5 py-0.5 text-xs font-semibold {$classes}"]) }}>{{ $label }}</span>
