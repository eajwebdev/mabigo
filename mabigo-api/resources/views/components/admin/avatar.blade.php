@props(['name', 'photo' => null, 'online' => null])
@php
    $words = preg_split('/\s+/', trim((string) $name)) ?: [''];
    $initials = mb_strtoupper(mb_substr($words[0], 0, 1).(count($words) > 1 ? mb_substr(end($words), 0, 1) : ''));
@endphp
<span {{ $attributes->class(['relative inline-flex shrink-0', 'size-10' => ! str_contains((string) $attributes->get('class'), 'size-')]) }}>
    @if ($photo)
        <img src="{{ \App\Support\PublicFile::url($photo) }}" alt="" class="size-full rounded-full object-cover" loading="lazy">
    @else
        <span class="flex size-full items-center justify-center rounded-full bg-navy-deep text-xs font-semibold text-white" aria-hidden="true">{{ $initials }}</span>
    @endif
    @if ($online !== null)<span class="absolute -bottom-0.5 -right-0.5 size-3 rounded-full border-2 border-white {{ $online ? 'bg-success' : 'bg-slate-400' }}" title="{{ $online ? 'Online' : 'Offline' }}"></span>@endif
</span>
