@php
    $facts = [
        ['shield-check', 'LGU-approved drivers', 'License and documents checked'],
        ['user', 'No account needed', 'Just your name and number'],
        ['map-pin', 'Live on the map', 'From acceptance to drop-off'],
        ['peso', 'Pay in cash', 'See the fare before you book'],
    ];
    $steps = [
        ['Open the app', 'Type your name and mobile number once. No account, no password.'],
        ['Set your trip', 'Your pickup is found by GPS. Choose the drop-off, the vehicle and how many will ride.'],
        ['A driver accepts', 'Nearby LGU-approved drivers get your booking. See the name, plate and live location.'],
        ['Ride and pay cash', 'Pay the driver in cash, then rate the trip. Salamat sa pagsakay!'],
    ];
    $audiences = [
        ['For passengers', 'smartphone', [
            'Book a habal-habal or pedicab from your phone',
            'See the estimated fare before you book',
            'Follow your driver live on the map, with arrival time',
            'Call your driver, or share your trip with family',
            'Hold the SOS button to alert the LGU in an emergency',
        ]],
        ['For drivers', 'motorbike', [
            'Register with your license, selfie, vehicle photo and OR/CR',
            'Get nearby bookings after the LGU approves you',
            'Go online or offline any time you want',
            'See your trips, fares and rating for the day',
            'Get a reminder before your license expires',
        ]],
        ['For the LGU of Mabinay', 'landmark', [
            'Check and approve every driver before they can work',
            'See all online drivers on one live map',
            'Replay any driver’s route for a chosen day',
            'Receive SOS alerts and passenger or driver reports',
            'Set fares by ordinance, and block abusive users',
        ]],
    ];
    $safety = [
        ['shield-check', 'LGU-approved drivers only', 'A driver cannot see bookings until an LGU admin has checked the license and documents.'],
        ['share', 'Live trip sharing', 'Send a link so your family can follow the trip in their browser. No app needed.'],
        ['siren', 'SOS button', 'Alerts the LGU admin panel with your trip and location, and offers the hotline and '.$emergency.'.'],
        ['lock', 'Your data is protected', 'Trip location records are deleted after '.$retentionDays.' days. Drivers are not tracked when offline.'],
    ];
    $faqs = [
        ['Is MabiGo free?', 'Yes, the app is free. You only pay the fare, in cash, to your driver.'],
        ['Do I need an account?', 'Passengers do not. You may use Google to fill in your name, but it is optional. Drivers must register and be approved by the LGU.'],
        ['Why does Android warn me when I install?', 'Android shows this for any app installed outside Google Play. Only install MabiGo from this page or from Google Play, and never from a link sent by a stranger.'],
        ['Does it work with weak signal?', 'Bookings need mobile data or Wi-Fi. If the live connection drops, the app keeps retrying and shows when the location was last updated. You can also call your driver.'],
        ['Which phones work?', 'Phones with Android '.$minAndroid.' or newer and Google Play services. There is no iPhone app.'],
        ['How do I update the app?', 'When a new version is out, the app tells you and opens the download. You can also download it again here and tap Update. Your trips and settings stay.'],
    ];
    $apps = [
        'passenger' => ['MabiGo', 'For anyone who needs a ride in Mabinay.', 'Download MabiGo'],
        'driver' => ['MabiGo Driver', 'For habal-habal and pedicab drivers. LGU approval is required.', 'Download MabiGo Driver'],
    ];
    $links = ['#features' => 'What it does', '#how' => 'How to book', '#safety' => 'Safety', '#faq' => 'Questions'];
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
<a href="#main" class="sr-only focus:not-sr-only focus:fixed focus:left-3 focus:top-3 focus:z-50 focus:rounded-xl focus:bg-white focus:px-4 focus:py-3">Skip to content</a>

<header class="on-navy sticky top-0 z-40 bg-navy/95 text-white backdrop-blur">
    <div class="mx-auto flex max-w-7xl items-center justify-between gap-4 px-4 py-3 sm:px-6">
        <a href="{{ route('home') }}" aria-label="MabiGo home"><img src="{{ asset('images/mabigo/mabigo-logo-horizontal-white.svg') }}" alt="MabiGo" width="120" height="35" class="h-9 w-auto"></a>
        <nav class="hidden items-center gap-1 text-sm font-medium md:flex" aria-label="Page">
            @foreach ($links as $href => $label)
                <a href="{{ $href }}" class="flex min-h-11 items-center rounded-xl px-4 text-white/80 transition-colors hover:bg-white/8 hover:text-white">{{ $label }}</a>
            @endforeach
        </nav>
        <a href="#download" class="btn btn-primary px-5"><x-icon name="download" class="size-4.5" />Download</a>
    </div>
</header>

<main id="main">
    {{-- Hero --}}
    <section class="on-navy relative overflow-hidden bg-navy text-white">
        <x-route-art :trip="false" class="pointer-events-none absolute inset-0 size-full" />
        <div class="relative mx-auto grid max-w-7xl gap-12 px-4 pt-14 sm:px-6 lg:grid-cols-[1.05fr_1fr] lg:pt-20">
            <div class="lg:self-center lg:pb-24">
                <p class="rise inline-flex items-center gap-2 rounded-full bg-white/10 px-4 py-2 text-sm font-medium"><x-icon name="landmark" class="size-4.5" />Municipality of Mabinay, Negros Oriental</p>
                <h1 class="rise mt-6 text-5xl font-bold leading-[1.05] tracking-tight sm:text-7xl" style="animation-delay:60ms">Sakay na,<br><span class="text-pink-bright">Mabinayanon!</span></h1>
                <p class="rise mt-6 max-w-xl text-lg leading-relaxed text-white/85" style="animation-delay:120ms">MabiGo is the habal-habal and pedicab booking app of Mabinay. Book a ride, watch your LGU-approved driver come to you on the map, and pay in cash.</p>
                <div class="rise mt-8 flex flex-wrap gap-3" style="animation-delay:180ms">
                    <a href="#download" class="btn btn-primary min-h-14 px-7 text-base">Get the app</a>
                    <a href="#how" class="btn min-h-14 px-7 text-base ring-1 ring-inset ring-white/30 hover:bg-white/10">How to book</a>
                </div>
                <p class="rise mt-5 text-sm text-white/75" style="animation-delay:240ms">Free on Android {{ $minAndroid }} or newer. Passengers need no account.</p>
            </div>
            <div class="rise relative mx-auto flex h-[27rem] w-full max-w-md justify-center sm:h-[36rem] lg:h-[40rem]" style="animation-delay:160ms" aria-hidden="true">
                <img src="{{ asset('images/landing/app-driver.webp') }}" alt="" width="540" height="1200" class="absolute right-0 top-20 w-[46%] rotate-6 rounded-[1.75rem] border-[6px] border-navy-deep shadow-pop sm:rounded-[2.25rem]">
                <img src="{{ asset('images/landing/app-home.webp') }}" alt="" width="540" height="1200" fetchpriority="high" class="absolute left-[6%] top-0 w-[58%] rounded-[2rem] border-[6px] border-navy-deep shadow-pop sm:rounded-[2.5rem]">
            </div>
        </div>
    </section>

    {{-- Facts strip --}}
    <section class="relative z-10 bg-white" aria-label="Why MabiGo">
        <ul class="mx-auto -mt-8 grid max-w-7xl grid-cols-1 divide-line rounded-t-3xl bg-white px-4 py-8 max-sm:divide-y sm:grid-cols-2 sm:px-6 lg:grid-cols-4 lg:divide-x">
            @foreach ($facts as [$icon, $title, $text])
                <li class="flex items-center gap-4 py-4 lg:px-6 lg:first:pl-0">
                    <span class="flex size-12 shrink-0 items-center justify-center rounded-2xl bg-pink/8 text-pink"><x-icon :name="$icon" class="size-6" /></span>
                    <span><span class="block font-semibold">{{ $title }}</span><span class="block text-sm text-ink-soft">{{ $text }}</span></span>
                </li>
            @endforeach
        </ul>
    </section>

    {{-- How to book --}}
    <section id="how" class="scroll-mt-20 bg-canvas">
        <div class="mx-auto grid max-w-7xl items-center gap-12 px-4 py-20 sm:px-6 lg:grid-cols-[1fr_24rem] lg:gap-20">
            <div>
                <h2 class="text-3xl font-bold tracking-tight sm:text-4xl">How to book a ride</h2>
                <ol class="mt-10">
                    @foreach ($steps as $i => [$title, $text])
                        <li class="relative flex gap-5 pb-9 last:pb-0">
                            @unless ($loop->last)<span class="absolute left-[1.375rem] top-11 h-[calc(100%-2.75rem)] border-l-2 border-dashed border-pink/40" aria-hidden="true"></span>@endunless
                            <span class="flex size-11 shrink-0 items-center justify-center rounded-full font-bold text-white {{ $loop->last ? 'bg-pink' : 'bg-navy' }}">{{ $i + 1 }}</span>
                            <div class="pt-1.5"><h3 class="text-xl font-semibold">{{ $title }}</h3><p class="mt-1 max-w-lg leading-relaxed text-slate-600">{{ $text }}</p></div>
                        </li>
                    @endforeach
                </ol>
                <p class="mt-10 inline-flex items-center gap-3 rounded-2xl bg-white px-5 py-4 text-sm shadow-card"><x-icon name="users" class="text-pink" />Up to {{ $maxPassengers['habal_habal'] }} passengers on a habal-habal and {{ $maxPassengers['pedicab'] }} on a pedicab.</p>
                @if ($fares)
                    <h3 class="mt-10 text-xl font-semibold">Official fares</h3>
                    <div class="mt-4 overflow-hidden rounded-2xl border border-line bg-white">
                        <table class="data-table stack">
                            <thead><tr><th>Vehicle</th><th class="text-right">Base</th><th class="text-right">Per km</th><th class="text-right">Minimum</th><th>Ordinance</th></tr></thead>
                            <tbody>
                                @foreach ($fares as $fare)
                                    <tr><td class="lead font-semibold">{{ $fare->vehicle_type->label() }}</td><td data-label="Base" class="text-right tabular-nums">₱{{ number_format($fare->base_fare, 2) }}</td><td data-label="Per km" class="text-right tabular-nums">₱{{ number_format($fare->per_km, 2) }}</td><td data-label="Minimum" class="text-right tabular-nums">₱{{ number_format($fare->minimum_fare, 2) }}</td><td data-label="Ordinance">{{ $fare->ordinance_no }}</td></tr>
                                @endforeach
                            </tbody>
                        </table>
                    </div>
                @endif
            </div>
            <img src="{{ asset('images/landing/app-ride.webp') }}" alt="MabiGo trip screen: the driver's position on the map, the driver's name with an LGU Verified badge, the plate, and buttons to call, share the trip and send an SOS" width="540" height="1200" loading="lazy" class="mx-auto w-full max-w-72 rounded-[2.5rem] border-[6px] border-navy shadow-pop lg:max-w-none">
        </div>
    </section>

    {{-- What it does --}}
    <section id="features" class="scroll-mt-20">
        <div class="mx-auto max-w-7xl px-4 py-20 sm:px-6">
            <h2 class="text-3xl font-bold tracking-tight sm:text-4xl">What MabiGo does</h2>
            <p class="mt-3 max-w-2xl text-lg text-ink-soft">One system connects passengers, drivers and the municipal government.</p>
            <div class="mt-10 grid gap-5 lg:grid-cols-3">
                @foreach ($audiences as $i => [$title, $icon, $points])
                    <article class="rounded-3xl p-7 {{ $i === 0 ? 'on-navy bg-navy text-white' : 'border border-line bg-white' }}">
                        <span class="flex size-13 items-center justify-center rounded-2xl {{ $i === 0 ? 'bg-pink text-white' : 'bg-pink/8 text-pink' }}"><x-icon :name="$icon" class="size-6.5" /></span>
                        <h3 class="mt-5 text-2xl font-semibold tracking-tight">{{ $title }}</h3>
                        <ul class="mt-5 space-y-3.5 {{ $i === 0 ? 'text-white/85' : 'text-slate-600' }}">
                            @foreach ($points as $point)
                                <li class="flex gap-3"><x-icon name="check" stroke="2.6" class="mt-1 size-4 {{ $i === 0 ? 'text-pink-bright' : 'text-pink' }}" />{{ $point }}</li>
                            @endforeach
                        </ul>
                    </article>
                @endforeach
            </div>
        </div>
    </section>

    {{-- Safety --}}
    <section id="safety" class="on-navy scroll-mt-20 bg-navy text-white">
        <div class="mx-auto grid max-w-7xl gap-12 px-4 py-20 sm:px-6 lg:grid-cols-[22rem_1fr] lg:gap-20">
            <div class="flex flex-col">
                <h2 class="text-3xl font-bold tracking-tight sm:text-4xl">Safety comes with every ride</h2>
                <p class="mt-4 leading-relaxed text-white/80">Before a driver can accept a single booking, the LGU has seen their license, their face and their vehicle.</p>
                <div class="mt-8 rounded-2xl bg-red-700 p-5">
                    <p class="flex items-center gap-3 font-semibold"><x-icon name="phone" />In an emergency</p>
                    <p class="mt-2">Call <a href="tel:{{ preg_replace('/[^\d+]/', '', $emergency) }}" class="font-bold underline underline-offset-4">{{ $emergency }}</a>@if ($hotline) or the LGU hotline <a href="tel:{{ preg_replace('/[^\d+]/', '', $hotline) }}" class="font-bold underline underline-offset-4">{{ $hotline }}</a>@endif.</p>
                </div>
            </div>
            <dl class="grid content-start gap-x-10 gap-y-10 sm:grid-cols-2">
                @foreach ($safety as [$icon, $title, $text])
                    <div>
                        <dt class="flex items-center gap-4 text-lg font-semibold"><span class="flex size-12 shrink-0 items-center justify-center rounded-2xl bg-white/10 text-pink-bright"><x-icon :name="$icon" class="size-6" /></span>{{ $title }}</dt>
                        <dd class="mt-3 leading-relaxed text-white/80">{{ $text }}</dd>
                    </div>
                @endforeach
            </dl>
        </div>
    </section>

    {{-- Download --}}
    <section id="download" class="scroll-mt-16 bg-canvas">
        <div class="mx-auto max-w-7xl px-4 py-20 sm:px-6">
            <h2 class="text-3xl font-bold tracking-tight sm:text-4xl">Download the app</h2>
            <p class="mt-3 text-lg text-ink-soft">Choose the app you need. Most people need only MabiGo.</p>
            <div class="mt-10 grid gap-5 lg:grid-cols-[1fr_1fr_20rem]">
                @foreach ($apps as $key => [$name, $for, $button])
                    @php $file = $downloads[$key]; @endphp
                    <article class="flex flex-col rounded-3xl border border-line bg-white p-7 shadow-card" data-app="{{ $key }}">
                        <div class="flex items-center gap-4">
                            <img src="{{ asset('images/mabigo/mabigo-mark-'.($key === 'driver' ? 'white' : 'color-on-dark').'.svg') }}" alt="" width="64" height="64" class="size-16 shrink-0 rounded-2xl p-2.5 {{ $key === 'driver' ? 'bg-pink' : 'bg-navy' }}">
                            <div><h3 class="text-2xl font-semibold tracking-tight">{{ $name }}</h3><p class="text-sm text-ink-soft">{{ $for }}</p></div>
                        </div>
                        <div class="mt-auto pt-7">
                        @if ($file)
                            {{-- ?v= = the newest file, never a copy cached by the phone's browser --}}
                            <a href="{{ route('download', $key) }}?v={{ $file['version_code'] }}" download="{{ $file['filename'] }}" class="btn min-h-14 w-full text-base {{ $key === 'driver' ? 'btn-navy' : 'btn-primary' }}"><x-icon name="download" />{{ $button }}</a>
                            <p class="mt-3 text-sm text-ink-soft">Version {{ $file['version'] }} · {{ number_format($file['size'] / 1048576, 1) }} MB · {{ \Illuminate\Support\Carbon::parse($file['published_at'])->format('M j, Y') }}</p>
                            @if ($file['notes'])<p class="mt-2 rounded-xl bg-canvas px-3 py-2 text-sm"><span class="font-semibold">What's new:</span> {{ $file['notes'] }}</p>@endif
                            <details class="mt-1 text-xs text-ink-soft"><summary class="min-h-9 py-2">Check the file (SHA-256)</summary><code class="block break-all">{{ $file['sha256'] }}</code></details>
                        @else
                            <p class="flex min-h-14 items-center justify-center rounded-xl bg-slate-100 px-6 text-center font-semibold text-ink-soft">Not yet available for download</p>
                            <p class="mt-3 text-sm text-ink-soft">The LGU will announce when the app is ready.</p>
                        @endif
                        </div>
                    </article>
                @endforeach
                <div class="px-1 py-2 lg:px-4">
                    <h3 class="font-semibold">How to install <span class="font-normal text-ink-soft">(Unsaon pag-install)</span></h3>
                    <ol class="mt-4 space-y-4 text-sm leading-relaxed text-slate-600">
                        @foreach (['Tap the download button on your Android phone and wait for the file.', 'Open the file. If Android asks, allow your browser to install apps.', 'Tap Install, then open the app and allow location.'] as $i => $text)
                            <li class="flex gap-3"><span class="flex size-7 shrink-0 items-center justify-center rounded-full bg-navy text-xs font-bold text-white">{{ $i + 1 }}</span><span class="pt-0.5">{{ $text }}</span></li>
                        @endforeach
                    </ol>
                    <p class="mt-5 rounded-xl bg-white px-4 py-3 text-sm leading-relaxed text-slate-600 shadow-card"><span class="font-semibold text-navy">Already have the app?</span> Download it again and tap <strong>Update</strong>. Your trips stay. If Android says "App not installed", remove the old app first, then install.</p>
                </div>
            </div>
        </div>
    </section>

    {{-- Questions --}}
    <section id="faq" class="scroll-mt-20">
        <div class="mx-auto grid max-w-7xl gap-10 px-4 py-20 sm:px-6 lg:grid-cols-[22rem_1fr] lg:gap-20">
            <div>
                <h2 class="text-3xl font-bold tracking-tight sm:text-4xl">Questions</h2>
                <p class="mt-3 text-ink-soft">What people in Mabinay ask before their first ride.</p>
            </div>
            <div class="divide-y divide-line border-y border-line">
                @foreach ($faqs as [$question, $answer])
                    <details class="group"><summary class="flex min-h-16 list-none items-center justify-between gap-4 text-lg font-semibold [&::-webkit-details-marker]:hidden">{{ $question }}<x-icon name="plus" class="text-pink transition-transform group-open:rotate-45" /></summary><p class="max-w-2xl pb-6 leading-relaxed text-slate-600">{{ $answer }}</p></details>
                @endforeach
            </div>
        </div>
    </section>
</main>

<footer class="on-navy bg-navy text-white">
    <div class="mx-auto flex max-w-7xl flex-col items-center justify-between gap-4 px-4 py-8 text-sm sm:px-6 lg:flex-row">
        <span class="text-center text-white/75">&copy; {{ now()->year }} MabiGo · Municipality of Mabinay, Negros Oriental</span>
        <nav class="flex gap-2" aria-label="Footer">
            <a href="{{ route('legal.privacy') }}" class="flex min-h-11 items-center px-3 hover:underline">Privacy</a>
            <a href="{{ route('legal.terms') }}" class="flex min-h-11 items-center px-3 hover:underline">Terms</a>
            <a href="{{ route('admin.login') }}" class="flex min-h-11 items-center px-3 hover:underline">LGU admin</a>
        </nav>
        <x-eaj-credit variant="dark" />
    </div>
</footer>
</body>
</html>
