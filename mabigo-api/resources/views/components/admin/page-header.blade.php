@props(['title', 'subtitle' => null, 'back' => null, 'backLabel' => 'Back'])
<div class="mb-6 flex flex-col gap-4 sm:flex-row sm:items-end sm:justify-between">
    <div class="min-w-0">
        @if ($back)
            <a href="{{ $back }}" wire:navigate class="-ml-1 mb-1 inline-flex min-h-9 items-center gap-1.5 rounded-lg px-1 text-sm font-medium text-ink-soft hover:text-navy"><x-icon name="arrow-left" class="size-4" />{{ $backLabel }}</a>
        @endif
        <h2 class="text-2xl font-bold tracking-tight text-navy sm:text-[1.75rem]">{{ $title }}</h2>
        @if ($subtitle)<p class="mt-1 max-w-3xl text-sm text-ink-soft">{{ $subtitle }}</p>@endif
    </div>
    @if (trim($slot))<div class="flex flex-wrap items-center gap-2">{{ $slot }}</div>@endif
</div>
