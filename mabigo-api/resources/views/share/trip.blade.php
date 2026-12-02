<!DOCTYPE html>
<html lang="en" class="h-full">
<head>
    <meta charset="utf-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <meta name="robots" content="noindex, nofollow">
    <meta name="theme-color" content="#0A1235">
    <title>MabiGo trip {{ $ride->code }}</title>
    <link rel="icon" href="{{ asset('favicon.ico') }}" sizes="any">
    <link rel="icon" href="{{ asset('favicon.svg') }}" type="image/svg+xml">
    <meta property="og:title" content="Follow my MabiGo ride">
    <meta property="og:image" content="{{ asset('og-image-1200x630.png') }}">
    @if (config('services.google_maps.js_key'))
        <meta name="google-maps-key" content="{{ config('services.google_maps.js_key') }}">
    @endif
    @vite(['resources/css/app.css', 'resources/js/share.js'])
</head>
<body class="flex min-h-full flex-col bg-canvas font-sans text-navy antialiased">
    <header class="on-navy flex min-h-14 items-center justify-between gap-3 bg-navy px-4 py-2 text-white">
        <a href="{{ route('home') }}" aria-label="MabiGo home"><img src="{{ asset('images/mabigo/mabigo-logo-horizontal-white.svg') }}" alt="MabiGo" width="110" height="32" class="h-8 w-auto"></a>
        <span class="text-sm text-white/80">Trip {{ $ride->code }}</span>
    </header>

    <main class="mx-auto w-full max-w-3xl flex-1 p-4" data-share data-endpoint="{{ route('trip.share.status', $ride->share_token) }}">
        <div class="overflow-hidden rounded-2xl border border-line bg-white shadow-card">
            <div data-map class="h-[55vh] min-h-72 w-full"></div>
            <div class="space-y-4 p-5">
                <div class="flex items-center justify-between gap-3">
                    <p class="text-xl font-bold" data-status>{{ $ride->status->label() }}</p>
                    <p class="font-semibold text-pink" data-eta></p>
                </div>
                <p class="text-sm text-ink-soft" data-updated></p>
                @if ($driver && $ride->status->hasDriver())
                    <div class="flex items-center gap-4 rounded-2xl bg-slate-50 p-4">
                        <x-admin.avatar :name="$driver->displayName()" :photo="$driver->photo_path" class="size-14" />
                        <div class="min-w-0">
                            <p class="font-semibold">{{ $driver->displayName() }}</p>
                            <p class="mt-0.5 inline-flex items-center gap-1 rounded-full bg-green-100 px-2 py-0.5 text-xs font-semibold text-green-800"><x-icon name="shield-check" class="size-3.5" />LGU Verified</p>
                            <p class="mt-1 text-sm text-ink-soft">{{ $driver->vehicle_type?->label() }}, <span class="font-semibold text-navy">{{ $driver->vehicleNumber() }}</span> {{ $driver->vehicle_color }}</p>
                        </div>
                    </div>
                @endif
                <p class="text-sm text-ink-soft">In an emergency call <a href="tel:911" class="link">911</a> or the Mabinay LGU.</p>
            </div>
        </div>
    </main>

    <footer class="flex justify-center border-t border-line bg-white py-3">
        <x-eaj-credit />
    </footer>
</body>
</html>
