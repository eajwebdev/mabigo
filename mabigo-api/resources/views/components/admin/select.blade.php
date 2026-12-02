@props(['label', 'name', 'hideLabel' => false])
<div>
    <label for="{{ $name }}" @class(['block text-sm font-medium', 'sr-only' => $hideLabel])>{{ $label }}</label>
    <select id="{{ $name }}" {{ $attributes->merge(['class' => 'field'.($hideLabel ? '' : ' mt-1.5')]) }}>{{ $slot }}</select>
</div>
