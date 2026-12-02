@props(['variant' => 'primary', 'type' => 'button', 'icon' => null])
@php
    $variantClass = in_array($variant, ['primary', 'navy', 'danger', 'success', 'ghost'], true) ? "btn-{$variant}" : 'btn-soft';
@endphp
<button type="{{ $type }}" {{ $attributes->merge(['class' => "btn {$variantClass}"]) }}>@if ($icon)<x-icon :name="$icon" class="size-4.5" />@endif{{ $slot }}</button>
