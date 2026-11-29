@php
    $user = auth()->user();
    $pendingCount = \App\Models\Driver::query()->where('status', \App\Enums\DriverStatus::Pending->value)->count();
    $openSos = \App\Models\SosAlert::query()->where('status', \App\Enums\SosStatus::Open->value)->count();
    $nav = [
        ['admin.dashboard', 'Dashboard', 'M3 12l9-9 9 9M5 10v10h5v-6h4v6h5V10', null],
        ['admin.approvals', 'Driver Approvals', 'M9 12l2 2 4-4M12 3l7 4v5c0 4.5-3 8-7 9-4-1-7-4.5-7-9V7z', $pendingCount],
        ['admin.drivers', 'Drivers', 'M16 7a4 4 0 11-8 0 4 4 0 018 0zM4 21v-1a6 6 0 0112 0v1', null],
        ['admin.live-map', 'Live Map', 'M9 20l-6-3V4l6 3 6-3 6 3v13l-6-3-6 3zM9 7v13M15 4v13', null],
        ['admin.history', 'Driver History', 'M12 8v4l3 3M21 12a9 9 0 11-18 0 9 9 0 0118 0z', null],
        ['admin.rides', 'Rides', 'M5 17h14M7 17l1.5-6h7L17 17M9 7h6', null],
        ['admin.sos', 'SOS Alerts', 'M12 9v4m0 4h.01M10.3 3.9L1.8 18a2 2 0 001.7 3h17a2 2 0 001.7-3L13.7 3.9a2 2 0 00-3.4 0z', $openSos],
        ['admin.reports', 'Reports & Blocks', 'M18.4 5.6L5.6 18.4M21 12a9 9 0 11-18 0 9 9 0 0118 0z', null],
        ['admin.fares', 'Fare Matrix', 'M12 8c-2 0-3 .9-3 2s1 2 3 2 3 .9 3 2-1 2-3 2m0-8V6m0 10v2', null],
        ['admin.settings', 'Settings', 'M10.3 4.3a1.7 1.7 0 013.4 0 1.7 1.7 0 002.6 1.1 1.7 1.7 0 012.3 2.3 1.7 1.7 0 001.1 2.6 1.7 1.7 0 010 3.4 1.7 1.7 0 00-1.1 2.6 1.7 1.7 0 01-2.3 2.3 1.7 1.7 0 00-2.6 1.1 1.7 1.7 0 01-3.4 0 1.7 1.7 0 00-2.6-1.1 1.7 1.7 0 01-2.3-2.3 1.7 1.7 0 00-1.1-2.6 1.7 1.7 0 010-3.4 1.7 1.7 0 001.1-2.6 1.7 1.7 0 012.3-2.3 1.7 1.7 0 002.6-1.1zM15 12a3 3 0 11-6 0 3 3 0 016 0z', null],
    ];
    if ($user?->isSuperAdmin()) {
        $nav[] = ['admin.admins', 'Admins', 'M17 20h5v-2a3 3 0 00-5.4-1.8M9 20H2v-2a3 3 0 015.4-1.8M15 7a3 3 0 11-6 0 3 3 0 016 0z', null];
    }
    $nav[] = ['admin.about', 'About', 'M13 16h-1v-4h-1m1-4h.01M21 12a9 9 0 11-18 0 9 9 0 0118 0z', null];
@endphp
<!DOCTYPE html>
<html lang="en" class="h-full">
<head>
    <x-layouts.head :title="$title ?? null" />
    @if (config('services.google_maps.js_key'))
        <meta name="google-maps-key" content="{{ config('services.google_maps.js_key') }}">
    @endif
    @livewireStyles
    @stack('head')
</head>
<body class="h-full bg-slate-50 font-sans text-navy antialiased" x-data="{ nav: false }">
<div class="flex min-h-full">
    {{-- Sidebar --}}
    <aside class="fixed inset-y-0 left-0 z-40 flex w-64 -translate-x-full flex-col bg-navy text-white transition-transform lg:static lg:translate-x-0"
           :class="nav ? 'translate-x-0' : ''" aria-label="Main navigation">
        <div class="flex h-16 items-center gap-2 border-b border-white/10 px-5">
            <a href="{{ route('admin.dashboard') }}" class="flex items-center gap-2" aria-label="MabiGo Admin home">
                <img src="{{ asset('images/mabigo/mabigo-logo-horizontal-white.svg') }}" alt="MabiGo" width="120" height="35" class="h-8 w-auto" data-mabigo-logo>
            </a>
            <span class="rounded bg-pink px-1.5 py-0.5 text-[10px] font-bold uppercase tracking-wider">Admin</span>
        </div>
        <nav class="flex-1 space-y-1 overflow-y-auto px-3 py-4">
            @foreach ($nav as [$route, $label, $icon, $badge])
                @php $active = request()->routeIs($route) || request()->routeIs($route.'.*'); @endphp
                <a href="{{ route($route) }}" wire:navigate
                   class="flex min-h-12 items-center gap-3 rounded-lg px-3 text-sm font-medium transition-colors {{ $active ? 'bg-white/10 text-white' : 'text-white/70 hover:bg-white/5 hover:text-white' }}"
                   @if($active) aria-current="page" @endif>
                    <svg class="size-5 shrink-0" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" viewBox="0 0 24 24" aria-hidden="true"><path d="{{ $icon }}"/></svg>
                    <span class="flex-1">{{ $label }}</span>
                    @if ($badge)
                        <span class="rounded-full bg-pink px-2 py-0.5 text-xs font-bold" data-badge="{{ $route }}">{{ $badge }}</span>
                    @endif
                </a>
            @endforeach
        </nav>
        <div class="border-t border-white/10 p-4 text-sm">
            <p class="truncate font-medium">{{ $user?->name }}</p>
            <p class="truncate text-white/60">{{ $user?->role?->label() }}</p>
            <form method="POST" action="{{ route('admin.logout') }}" class="mt-2">
                @csrf
                <button class="text-pink-bright hover:underline">Sign out</button>
            </form>
        </div>
    </aside>
    <div class="fixed inset-0 z-30 bg-navy/50 lg:hidden" x-show="nav" x-cloak @click="nav = false"></div>

    {{-- Main --}}
    <div class="flex min-w-0 flex-1 flex-col">
        <header class="sticky top-0 z-20 flex h-16 items-center gap-3 border-b border-slate-200 bg-white px-4 sm:px-6">
            <button type="button" class="-ml-2 flex size-12 items-center justify-center rounded-lg text-navy lg:hidden" @click="nav = true" aria-label="Open menu">
                <svg class="size-6" fill="none" stroke="currentColor" stroke-width="2" viewBox="0 0 24 24"><path stroke-linecap="round" d="M4 6h16M4 12h16M4 18h16"/></svg>
            </button>
            <img src="{{ asset('images/mabigo/mabigo-logo-horizontal-notag.svg') }}" alt="MabiGo" width="110" height="32" class="h-8 w-auto lg:hidden" data-mabigo-logo>
            <h1 class="hidden truncate text-lg font-semibold lg:block">{{ $title ?? 'Dashboard' }}</h1>
            <div class="ml-auto flex items-center gap-3 text-sm text-slate-brand">
                <span class="hidden sm:inline">Municipality of Mabinay</span>
                <span id="realtime-status" class="inline-flex items-center gap-1.5 rounded-full bg-slate-100 px-2.5 py-1 text-xs font-medium" title="Real-time connection">
                    <span class="size-2 rounded-full bg-slate-400" data-dot></span><span data-label>Connecting…</span>
                </span>
            </div>
        </header>

        <main class="flex-1">
            <div class="mx-auto max-w-7xl px-4 py-6 sm:px-6">
                @if (session('status'))
                    <div class="mb-4 rounded-lg border border-green-200 bg-green-50 px-4 py-3 text-sm text-green-800" role="status">{{ session('status') }}</div>
                @endif
                {{ $slot }}
            </div>
        </main>

        <footer class="border-t border-slate-200 bg-white">
            <div class="mx-auto flex max-w-7xl flex-col items-center justify-between gap-2 px-4 py-4 text-sm text-slate-brand sm:flex-row sm:px-6">
                <span>&copy; {{ now()->year }} MabiGo &middot; LGU of Mabinay, Negros Oriental</span>
                <x-eaj-credit />
            </div>
        </footer>
    </div>
</div>
<x-admin.sos-alarm />
@livewireScripts
@stack('scripts')
</body>
</html>
