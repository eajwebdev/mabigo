@props(['label', 'name', 'type' => 'text', 'hint' => null])
@php $model = $attributes->wire('model')->value() ?: $name; @endphp
<div>
    <label for="{{ $name }}" class="block text-sm font-medium">{{ $label }}</label>
    <input id="{{ $name }}" type="{{ $type }}" {{ $attributes->merge(['class' => 'field mt-1.5']) }}>
    @if ($hint)<p class="mt-1.5 text-xs text-ink-soft">{{ $hint }}</p>@endif
    @error($model) <p class="mt-1.5 flex items-center gap-1.5 text-sm text-red-700" role="alert"><x-icon name="alert" class="size-4" />{{ $message }}</p> @enderror
</div>
