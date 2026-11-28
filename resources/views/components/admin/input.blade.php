@props(['label', 'name', 'type' => 'text', 'hint' => null])
<div>
    <label for="{{ $name }}" class="block text-sm font-medium">{{ $label }}</label>
    <input id="{{ $name }}" type="{{ $type }}" {{ $attributes->merge(['class' => 'mt-1 block w-full rounded-lg border-slate-300 text-sm shadow-sm focus:border-pink focus:ring-pink']) }}>
    @if ($hint)<p class="mt-1 text-xs text-slate-brand">{{ $hint }}</p>@endif
    @error($attributes->wire('model')->value() ?: $name) <p class="mt-1 text-sm text-red-600">{{ $message }}</p> @enderror
</div>
