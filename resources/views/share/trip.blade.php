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
<body class="flex min-h-full flex-col bg-slate-50 font-sans text-navy antialiased">
    <header class="flex items-center justify-between bg-white px-4 py-3 shadow-sm">
        <img src="{{ asset('images/mabigo/mabigo-logo-horizontal-notag.svg') }}" alt="MabiGo" class="h-8 w-auto">
        <span class="text-sm text-slate-brand">Trip {{ $ride->code }}</span>
    </header>

    <main class="mx-auto w-full max-w-3xl flex-1 p-4" data-share data-endpoint="{{ route('trip.share.status', $ride->share_token) }}">
        <div class="overflow-hidden rounded-2xl border border-slate-200 bg-white shadow-sm">
            <div data-map class="h-[55vh] min-h-72 w-full"></div>
            <div class="space-y-3 p-4">
                <div class="flex items-center justify-between">
                    <p class="text-lg font-semibold" data-status>{{ $ride->status->label() }}</p>
                    <p class="text-sm font-medium text-pink" data-eta></p>
                </div>
                <p class="text-sm text-slate-brand" data-updated></p>
                @if ($driver && $ride->status->hasDriver())
                    <div class="flex items-center gap-3 rounded-xl bg-slate-50 p-3">
                        @if ($driver->photo_path)
                            <img src="{{ \Illuminate\Support\Facades\Storage::disk('public')->url($driver->photo_path) }}" alt="" class="size-14 rounded-full object-cover">
                        @endif
                        <div>
                            <p class="font-semibold">{{ $driver->displayName() }} <span class="ml-1 rounded-full bg-green-100 px-2 py-0.5 text-xs font-semibold text-green-800">LGU Verified</span></p>
                            <p class="text-sm text-slate-brand">{{ $driver->vehicle_type?->label() }} · <span class="font-semibold text-navy">{{ $driver->vehicleNumber() }}</span> · {{ $driver->vehicle_color }}</p>
                        </div>
                    </div>
                @endif
                <p class="text-xs text-slate-brand">In an emergency call 911 or the Mabinay LGU.</p>
            </div>
        </div>
    </main>

    <footer class="flex justify-center border-t border-slate-200 bg-white py-4">
        <x-eaj-credit />
    </footer>
</body>
</html>
