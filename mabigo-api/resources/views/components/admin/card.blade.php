@props(['title' => null, 'subtitle' => null, 'icon' => null, 'padding' => true])
<section {{ $attributes->merge(['class' => 'min-w-0 rounded-2xl border border-line bg-white shadow-card']) }}>
    @if ($title)
        <header class="flex min-h-14 flex-wrap items-center justify-between gap-x-4 gap-y-2 border-b border-line px-5 py-3">
            <div class="flex min-w-0 items-center gap-3">
                @if ($icon)<span class="flex size-9 shrink-0 items-center justify-center rounded-xl bg-pink/8 text-pink"><x-icon :name="$icon" class="size-4.5" /></span>@endif
                <div class="min-w-0">
                    <h3 class="font-semibold">{{ $title }}</h3>
                    @if ($subtitle)<p class="text-xs text-ink-soft">{{ $subtitle }}</p>@endif
                </div>
            </div>
            {{ $actions ?? '' }}
        </header>
    @endif
    <div @class(['p-5' => $padding])>{{ $slot }}</div>
</section>
