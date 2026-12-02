@props(['items'])
<dl {{ $attributes->merge(['class' => 'divide-y divide-line text-sm']) }}>
    @foreach ($items as $label => $value)
        <div class="flex justify-between gap-4 py-2 first:pt-0 last:pb-0"><dt class="shrink-0 text-ink-soft">{{ $label }}</dt><dd class="min-w-0 text-right font-medium break-words">{{ blank($value) ? '—' : $value }}</dd></div>
    @endforeach
</dl>
