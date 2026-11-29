@php
    $steps = [
        ['Open the app', 'Type your name and mobile number once. No account, no password.'],
        ['Set your trip', 'Your pickup is found by GPS. Choose the drop-off, the vehicle and how many will ride.'],
        ['A driver accepts', 'Nearby LGU-approved drivers get your booking. See the name, plate and live location.'],
        ['Ride and pay cash', 'Pay the driver in cash, then rate the trip. Salamat sa pagsakay!'],
    ];
    $audiences = [
        'For passengers' => [
            'Book a habal-habal or pedicab from your phone',
            'See the estimated fare before you book',
            'Follow your driver live on the map, with arrival time',
            'Call your driver, or share your trip with family',
            'Hold the SOS button to alert the LGU in an emergency',
        ],
        'For drivers' => [
            'Register with your license, selfie, vehicle photo and OR/CR',
            'Get nearby bookings after the LGU approves you',
            'Go online or offline any time you want',
            'See your trips, fares and rating for the day',
            'Get a reminder before your license expires',
        ],
        'For the LGU of Mabinay' => [
            'Check and approve every driver before they can work',
            'See all online drivers on one live map',
            'Replay any driver’s route for a chosen day',
            'Receive SOS alerts and passenger or driver reports',
            'Set fares by ordinance, and block abusive users',
        ],
    ];
    $safety = [
        ['LGU-approved drivers only', 'A driver cannot see bookings until an LGU admin has checked the license and documents.'],
        ['Live trip sharing', 'Send a link so your family can follow the trip in their browser. No app needed.'],
        ['SOS button', 'Alerts the LGU admin panel with your trip and location, and offers the hotline and 911.'],
        ['Your data is protected', 'Trip location records are deleted after '.\App\Support\Settings::int('ride_locations_retention_days').' days. Drivers are not tracked when offline.'],
    ];
    $faqs = [
        ['Is MabiGo free?', 'Yes, the app is free. You only pay the fare, in cash, to your driver.'],
        ['Do I need an account?', 'Passengers do not. Drivers must register and be approved by the LGU.'],
        ['Why does Android warn me when I install?', 'Android shows this for any app installed outside Google Play. Only install MabiGo from this page or from Google Play, and never from a link sent by a stranger.'],
        ['Does it work with weak signal?', 'Bookings need mobile data or Wi-Fi. If the live connection drops, the app keeps retrying and shows when the location was last updated. You can also call your driver.'],
        ['Which phones work?', 'Phones with Android 6.0 or newer and Google Play services. There is no iPhone app.'],
    ];
    $apps = [
        'passenger' => ['MabiGo', 'For anyone who needs a ride in Mabinay.', 'Download MabiGo'],
        'driver' => ['MabiGo Driver', 'For habal-habal and pedicab drivers. LGU approval is required.', 'Download MabiGo Driver'],
    ];
@endphp
<!DOCTYPE html>
<html lang="en" class="scroll-smooth">
<head>
    <meta charset="utf-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <meta name="theme-color" content="#0A1235">
    <title>MabiGo · Habal-habal and pedicab booking in Mabinay</title>
    <meta name="description" content="Book an LGU-approved habal-habal or pedicab in Mabinay, Negros Oriental. Free Android app, no account needed.">
    <link rel="icon" href="{{ asset('favicon.ico') }}" sizes="any">
    <link rel="icon" href="{{ asset('favicon.svg') }}" type="image/svg+xml">
    <link rel="apple-touch-icon" href="{{ asset('apple-touch-icon.png') }}">
    <meta property="og:title" content="MabiGo: Sakay na, Mabinayanon!">
    <meta property="og:description" content="Book an LGU-approved habal-habal or pedicab in Mabinay. Free, no account needed.">
    <meta property="og:image" content="{{ asset('og-image-1200x630.png') }}">
    @vite(['resources/css/app.css'])
</head>
<body class="bg-white font-sans text-navy antialiased">
<a href="#main" class="sr-only focus:not-sr-only focus:absolute focus:z-50 focus:bg-white focus:p-3">Skip to content</a>

<header class="sticky top-0 z-40 border-b border-white/10 bg-navy text-white">
    <div class="mx-auto flex max-w-6xl items-center justify-between gap-4 px-4 py-3">
        <a href="{{ route('home') }}" aria-label="MabiGo home"><img src="{{ asset('images/mabigo/mabigo-logo-horizontal-white.svg') }}" alt="MabiGo" width="120" height="35" class="h-9 w-auto"></a>
        <nav class="hidden items-center gap-6 text-sm font-medium md:flex" aria-label="Page">
            <a href="#features" class="py-3 text-white/80 hover:text-white">What it does</a>
            <a href="#how" class="py-3 text-white/80 hover:text-white">How to book</a>
            <a href="#safety" class="py-3 text-white/80 hover:text-white">Safety</a>
            <a href="#faq" class="py-3 text-white/80 hover:text-white">Questions</a>
        </nav>
        <a href="#download" class="inline-flex min-h-12 items-center rounded-xl bg-pink px-5 text-sm font-semibold hover:bg-pink-bright focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-white">Download</a>
    </div>
</header>

<main id="main">
    <section class="overflow-hidden bg-navy text-white">
        <div class="mx-auto grid max-w-6xl items-end gap-10 px-4 pt-12 lg:grid-cols-[1.1fr_1fr] lg:pt-16">
            <div class="pb-12 lg:self-center lg:pb-20">
                <h1 class="text-4xl font-bold leading-tight sm:text-6xl">Sakay na,<br><span class="text-pink-bright">Mabinayanon!</span></h1>
                <p class="mt-5 max-w-xl text-lg text-white/85">MabiGo is the habal-habal and pedicab booking app for the Municipality of Mabinay. Book a ride, see your LGU-approved driver coming on the map, and pay in cash.</p>
                <div class="mt-8 flex flex-wrap gap-3">
                    <a href="#download" class="inline-flex min-h-14 items-center rounded-xl bg-pink px-7 font-semibold hover:bg-pink-bright focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-white">Get the app</a>
                    <a href="#how" class="inline-flex min-h-14 items-center rounded-xl border border-white/30 px-7 font-semibold hover:bg-white/10">How to book</a>
                </div>
                <p class="mt-5 text-sm text-white/70">Free · Android 6.0 or newer · No account for passengers</p>
            </div>
            <div class="flex justify-center gap-5" aria-hidden="true">
                <img src="{{ asset('images/landing/app-welcome.webp') }}" alt="" width="480" height="1040" class="-mb-24 w-44 rounded-[1.75rem] border-4 border-white/15 sm:w-60">
                <img src="{{ asset('images/landing/app-driver-offer.webp') }}" alt="" width="480" height="1040" class="-mb-36 mt-14 w-44 self-start rounded-[1.75rem] border-4 border-white/15 sm:w-60">
            </div>
        </div>
    </section>

    <section id="download" class="scroll-mt-20 bg-slate-50">
        <div class="mx-auto max-w-6xl px-4 py-16">
            <h2 class="text-3xl font-bold">Download the app</h2>
            <p class="mt-2 text-slate-brand">Choose the app you need. Most people need only MabiGo.</p>
            <div class="mt-8 grid gap-6 md:grid-cols-2">
                @foreach ($apps as $key => [$name, $for, $button])
                    @php $file = $downloads[$key]; @endphp
                    <article class="flex flex-col rounded-2xl border border-slate-200 bg-white p-6" data-app="{{ $key }}">
                        <div class="flex items-center gap-4">
                            <img src="{{ asset('images/mabigo/mabigo-mark-'.($key === 'driver' ? 'white' : 'color').'.svg') }}" alt="" width="56" height="56" class="size-14 rounded-2xl p-2 {{ $key === 'driver' ? 'bg-pink' : 'bg-navy' }}">
                            <div><h3 class="text-xl font-semibold">{{ $name }}</h3><p class="text-sm text-slate-brand">{{ $for }}</p></div>
                        </div>
                        @if ($file)
                            <a href="{{ route('download', $key) }}" class="mt-6 inline-flex min-h-14 items-center justify-center rounded-xl px-6 font-semibold text-white focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-navy {{ $key === 'driver' ? 'bg-navy hover:bg-navy-deep' : 'bg-pink hover:bg-pink-bright' }}">{{ $button }}</a>
                            <p class="mt-3 text-sm text-slate-brand">Version {{ $file['version'] }} · {{ number_format($file['size'] / 1048576, 1) }} MB · {{ \Illuminate\Support\Carbon::parse($file['published_at'])->format('M j, Y') }}</p>
                            <details class="mt-2 text-xs text-slate-brand"><summary class="cursor-pointer py-2">Check the file (SHA-256)</summary><code class="block break-all">{{ $file['sha256'] }}</code></details>
                        @else
                            <p class="mt-6 flex min-h-14 items-center justify-center rounded-xl bg-slate-100 px-6 text-center font-semibold text-slate-brand">Not yet available for download</p>
                            <p class="mt-3 text-sm text-slate-brand">The LGU will announce when the app is ready.</p>
                        @endif
                    </article>
                @endforeach
            </div>
            <div class="mt-8 rounded-2xl border border-slate-200 bg-white p-6">
                <h3 class="font-semibold">How to install (Unsaon pag-install)</h3>
                <ol class="mt-3 list-decimal space-y-2 pl-5 text-slate-brand">
                    <li>Tap the download button on your Android phone and wait for the file.</li>
                    <li>Open the file. If Android asks, allow your browser to install apps.</li>
                    <li>Tap <strong class="text-navy">Install</strong>, then open the app and allow location.</li>
                </ol>
            </div>
        </div>
    </section>

    <section id="features" class="scroll-mt-20">
        <div class="mx-auto max-w-6xl px-4 py-16">
            <h2 class="text-3xl font-bold">What MabiGo does</h2>
            <p class="mt-2 max-w-2xl text-slate-brand">One system connects passengers, drivers and the municipal government.</p>
            <div class="mt-8 grid gap-10 md:grid-cols-3">
                @foreach ($audiences as $title => $points)
                    <div class="border-t-4 border-pink pt-5">
                        <h3 class="text-xl font-semibold">{{ $title }}</h3>
                        <ul class="mt-4 space-y-3 text-slate-600">
                            @foreach ($points as $point)
                                <li class="flex gap-3"><svg class="mt-1 size-4 shrink-0 text-pink" viewBox="0 0 16 16" fill="none" stroke="currentColor" stroke-width="2.5" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M3 8.5l3.5 3.5L13 4.5"/></svg>{{ $point }}</li>
                            @endforeach
                        </ul>
                    </div>
                @endforeach
            </div>
        </div>
    </section>

    <section id="how" class="scroll-mt-20 bg-slate-50">
        <div class="mx-auto grid max-w-6xl items-center gap-12 px-4 py-16 lg:grid-cols-[1fr_22rem]">
            <div>
                <h2 class="text-3xl font-bold">How to book a ride</h2>
                <ol class="mt-8 space-y-6">
                    @foreach ($steps as $i => [$title, $text])
                        <li class="flex gap-5"><span class="flex size-11 shrink-0 items-center justify-center rounded-full bg-navy font-bold text-white">{{ $i + 1 }}</span><div><h3 class="text-lg font-semibold">{{ $title }}</h3><p class="text-slate-600">{{ $text }}</p></div></li>
                    @endforeach
                </ol>
                <p class="mt-8 text-sm text-slate-brand">Up to {{ $maxPassengers['habal_habal'] }} passengers on a habal-habal and {{ $maxPassengers['pedicab'] }} on a pedicab.</p>
                @if ($fares)
                    <h3 class="mt-8 text-lg font-semibold">Official fares</h3>
                    <div class="mt-3 overflow-x-auto">
                        <table class="w-full text-left text-sm">
                            <thead><tr class="border-b border-slate-300"><th class="py-2 pr-4">Vehicle</th><th class="py-2 pr-4">Base</th><th class="py-2 pr-4">Per km</th><th class="py-2 pr-4">Minimum</th><th class="py-2">Ordinance</th></tr></thead>
                            <tbody>
                                @foreach ($fares as $fare)
                                    <tr class="border-b border-slate-200"><td class="py-2 pr-4 font-medium">{{ $fare->vehicle_type->label() }}</td><td class="py-2 pr-4">₱{{ number_format($fare->base_fare, 2) }}</td><td class="py-2 pr-4">₱{{ number_format($fare->per_km, 2) }}</td><td class="py-2 pr-4">₱{{ number_format($fare->minimum_fare, 2) }}</td><td class="py-2">{{ $fare->ordinance_no }}</td></tr>
                                @endforeach
                            </tbody>
                        </table>
                    </div>
                @endif
            </div>
            <img src="{{ asset('images/landing/app-on-trip.webp') }}" alt="MabiGo trip screen with the driver's name, LGU Verified badge, plate, call, share and SOS buttons" width="480" height="520" loading="lazy" class="mx-auto w-full max-w-sm rounded-3xl border border-slate-200">
        </div>
    </section>

    <section id="safety" class="scroll-mt-20">
        <div class="mx-auto max-w-6xl px-4 py-16">
            <h2 class="text-3xl font-bold">Safety</h2>
            <dl class="mt-8 grid gap-x-12 gap-y-8 md:grid-cols-2">
                @foreach ($safety as [$title, $text])
                    <div><dt class="text-lg font-semibold">{{ $title }}</dt><dd class="mt-1 text-slate-600">{{ $text }}</dd></div>
                @endforeach
            </dl>
            <p class="mt-10 rounded-2xl bg-navy px-6 py-5 text-white">In an emergency call <a href="tel:911" class="font-bold underline">911</a>@if ($hotline) or the LGU hotline <a href="tel:{{ preg_replace('/[^\d+]/', '', $hotline) }}" class="font-bold underline">{{ $hotline }}</a>@endif.</p>
        </div>
    </section>

    <section id="faq" class="scroll-mt-20 bg-slate-50">
        <div class="mx-auto max-w-3xl px-4 py-16">
            <h2 class="text-3xl font-bold">Questions</h2>
            <div class="mt-6 divide-y divide-slate-200 border-y border-slate-200">
                @foreach ($faqs as [$question, $answer])
                    <details class="group py-1"><summary class="flex min-h-12 cursor-pointer items-center justify-between gap-4 font-semibold">{{ $question }}<span class="text-xl text-pink group-open:rotate-45" aria-hidden="true">+</span></summary><p class="pb-4 text-slate-600">{{ $answer }}</p></details>
                @endforeach
            </div>
        </div>
    </section>
</main>

<footer class="bg-navy text-white">
    <div class="mx-auto flex max-w-6xl flex-col items-center justify-between gap-5 px-4 py-8 text-sm md:flex-row">
        <span class="text-white/70">&copy; {{ now()->year }} MabiGo · Municipality of Mabinay, Negros Oriental</span>
        <nav class="flex gap-6" aria-label="Footer">
            <a href="{{ route('legal.privacy') }}" class="py-3 hover:underline">Privacy</a>
            <a href="{{ route('legal.terms') }}" class="py-3 hover:underline">Terms</a>
            <a href="{{ route('admin.login') }}" class="py-3 hover:underline">LGU admin</a>
        </nav>
        <x-eaj-credit variant="dark" />
    </div>
</footer>
</body>
</html>