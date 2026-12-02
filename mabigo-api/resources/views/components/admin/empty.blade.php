@props(['icon' => 'inbox', 'title', 'text' => null])
<div {{ $attributes->merge(['class' => 'flex flex-col items-center px-5 py-12 text-center']) }}>
    <span class="flex size-12 items-center justify-center rounded-2xl bg-slate-100 text-slate-500"><x-icon :name="$icon" class="size-6" /></span>
    <p class="mt-3 font-semibold">{{ $title }}</p>
    @if ($text)<p class="mt-1 max-w-sm text-sm text-ink-soft">{{ $text }}</p>@endif
    @if (trim($slot))<div class="mt-4">{{ $slot }}</div>@endif
</div>
