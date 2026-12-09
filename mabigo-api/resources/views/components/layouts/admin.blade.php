@php
    $user = auth()->user();
    $pendingCount = \App\Models\Driver::query()->where('status', \App\Enums\DriverStatus::Pending->value)->count();
    $openSos = \App\Models\SosAlert::query()->where('status', \App\Enums\SosStatus::Open->value)->count();
    $groups = [
        'Monitor' => [
            ['admin.dashboard', 'Dashboard', 'dashboard', null],
            ['admin.live-map', 'Live Map', 'map', null],
            ['admin.sos', 'SOS Alerts', 'siren', $openSos],
            ['admin.rides', 'Rides', 'route', null],
        ],
        'Drivers' => [
            ['admin.approvals', 'Driver Approvals', 'shield-check', $pendingCount],
            ['admin.drivers', 'Drivers', 'users', null],
            ['admin.history', 'Driver History', 'history', null],
        ],
        'Manage' => array_values(array_filter([
            ['admin.reports', 'Reports & Blocks', 'flag', null],
            ['admin.fares', 'Fare Matrix', 'peso', null],
            ['admin.settings', 'Settings', 'settings', null],
            ['admin.app-updates', 'App Updates', 'smartphone', null],
            $user?->isSuperAdmin() ? ['admin.admins', 'Admins', 'key', null] : null,
            ['admin.about', 'About', 'info', null],
        ])),
    ];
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
<body class="min-h-full bg-canvas font-sans text-navy antialiased" x-data="{ nav: false }" @keydown.escape.window="nav = false">
<a href="#content" class="sr-only focus:not-sr-only focus:fixed focus:left-3 focus:top-3 focus:z-[70] focus:rounded-xl focus:bg-white focus:px-4 focus:py-3 focus:shadow-pop">Skip to content</a>

{{-- Sidebar --}}
<aside class="on-navy fixed inset-y-0 left-0 z-40 flex w-64 -translate-x-full flex-col bg-navy text-white transition-transform duration-200 lg:translate-x-0"
       :class="nav ? 'translate-x-0!' : ''" aria-label="Main navigation">
    <div class="flex h-16 shrink-0 items-center justify-between gap-2 px-5">
        <a href="{{ route('admin.dashboard') }}" wire:navigate class="flex items-center gap-2.5" aria-label="MabiGo Admin home">
            <img src="{{ asset('images/mabigo/mabigo-logo-horizontal-white.svg') }}" alt="MabiGo" width="120" height="35" class="h-8 w-auto" data-mabigo-logo>
            <span class="rounded-md bg-white/10 px-2 py-0.5 text-xs font-semibold">Admin</span>
        </a>
        <button type="button" class="flex size-11 items-center justify-center rounded-xl text-white/80 hover:bg-white/10 lg:hidden" @click="nav = false" aria-label="Close menu"><x-icon name="x" /></button>
    </div>
    <nav class="flex-1 space-y-6 overflow-y-auto px-3 py-4 [scrollbar-color:#ffffff33_transparent] [scrollbar-width:thin]">
        @foreach ($groups as $group => $items)
            <div>
                <p class="px-3 pb-1.5 text-xs font-medium text-white/55">{{ $group }}</p>
                <ul class="space-y-0.5">
                    @foreach ($items as [$route, $label, $icon, $badge])
                        @php $active = request()->routeIs($route) || request()->routeIs($route.'.*'); @endphp
                        <li>
                            <a href="{{ route($route) }}" wire:navigate
                               class="flex min-h-11 items-center gap-3 rounded-xl px-3 text-sm font-medium transition-colors {{ $active ? 'bg-pink text-white' : 'text-white/75 hover:bg-white/8 hover:text-white' }}"
                               @if($active) aria-current="page" @endif>
                                <x-icon :name="$icon" />
                                <span class="flex-1">{{ $label }}</span>
                                @if ($badge)
                                    <span class="min-w-6 rounded-full px-2 py-0.5 text-center text-xs font-bold {{ $active ? 'bg-white text-pink' : ($route === 'admin.sos' ? 'bg-red-600 text-white' : 'bg-white text-navy') }}" data-badge="{{ $route }}">{{ $badge }}</span>
                                @endif
                            </a>
                        </li>
                    @endforeach
                </ul>
            </div>
        @endforeach
    </nav>
    <div class="flex shrink-0 items-center gap-3 border-t border-white/10 p-4">
        <span class="flex size-10 shrink-0 items-center justify-center rounded-full bg-white/10 text-sm font-semibold" aria-hidden="true">{{ mb_strtoupper(mb_substr((string) $user?->name, 0, 1)) }}</span>
        <div class="min-w-0 flex-1 text-sm">
            <p class="truncate font-medium">{{ $user?->name }}</p>
            <p class="truncate text-xs text-white/60">{{ $user?->role?->label() }}</p>
        </div>
        <form method="POST" action="{{ route('admin.logout') }}">
            @csrf
            <button class="flex size-11 items-center justify-center rounded-xl text-white/75 hover:bg-white/10 hover:text-white" aria-label="Sign out" title="Sign out"><x-icon name="log-out" /></button>
        </form>
    </div>
</aside>
<div class="fixed inset-0 z-30 bg-navy/60 lg:hidden" x-show="nav" x-cloak x-transition.opacity @click="nav = false"></div>

{{-- Main --}}
<div class="flex min-h-screen flex-col lg:pl-64">
    <header class="sticky top-0 z-20 flex h-16 shrink-0 items-center gap-3 border-b border-line bg-white/95 px-4 backdrop-blur sm:px-6 lg:px-8">
        <button type="button" class="icon-btn -ml-2 text-navy lg:hidden" @click="nav = true" aria-label="Open menu"><x-icon name="menu" class="size-6" /></button>
        <img src="{{ asset('images/mabigo/mabigo-logo-horizontal-notag.svg') }}" alt="MabiGo" width="110" height="32" class="h-8 w-auto lg:hidden" data-mabigo-logo>
        <div class="hidden min-w-0 lg:block">
            <p class="text-sm font-semibold">Municipality of Mabinay</p>
            <p class="text-xs text-ink-soft">{{ now()->format('l, F j, Y') }}</p>
        </div>
        <div class="ml-auto flex items-center gap-2 text-sm">
            <a href="{{ route('home') }}" target="_blank" rel="noopener" class="hidden min-h-11 items-center gap-2 rounded-xl px-3 font-medium text-ink-soft hover:bg-slate-100 hover:text-navy md:inline-flex"><x-icon name="external" class="size-4" />Public site</a>
            @if ($openSos)
                <a href="{{ route('admin.sos') }}" wire:navigate class="inline-flex min-h-11 items-center gap-2 rounded-xl bg-red-600 px-3.5 font-semibold text-white hover:bg-red-700"><x-icon name="siren" class="size-4.5" />{{ $openSos }} SOS</a>
            @endif
            <span id="realtime-status" class="inline-flex items-center gap-2 rounded-full bg-slate-100 px-3 py-1.5 text-xs font-medium text-navy" title="Real-time connection">
                <span class="size-2 rounded-full bg-slate-400" data-dot></span><span data-label>Connecting…</span>
            </span>
        </div>
    </header>

    <main id="content" class="flex-1">
        <div class="mx-auto max-w-[90rem] px-4 py-6 sm:px-6 lg:px-8 lg:py-8">
            @if (session('status'))
                <x-admin.alert tone="success">{{ session('status') }}</x-admin.alert>
            @endif
            {{ $slot }}
        </div>
    </main>

    <footer class="border-t border-line bg-white">
        <div class="mx-auto flex max-w-[90rem] flex-col items-center justify-between gap-1 px-4 py-3 text-sm text-ink-soft sm:flex-row sm:px-6 lg:px-8">
            <span>&copy; {{ now()->year }} MabiGo &middot; LGU of Mabinay, Negros Oriental</span>
            <x-eaj-credit />
        </div>
    </footer>
</div>
<x-admin.sos-alarm />
@livewireScripts
@stack('scripts')
</body>
</html>
