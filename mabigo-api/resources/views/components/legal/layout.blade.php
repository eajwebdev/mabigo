<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="utf-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <meta name="theme-color" content="#0A1235">
    <title>{{ $title }} · MabiGo</title>
    <link rel="icon" href="{{ asset('favicon.ico') }}" sizes="any">
    <link rel="icon" href="{{ asset('favicon.svg') }}" type="image/svg+xml">
    @vite(['resources/css/app.css'])
</head>
<body class="bg-canvas font-sans text-navy antialiased">
    <header class="on-navy bg-navy text-white">
        <div class="mx-auto flex max-w-4xl items-center justify-between px-4 py-3">
            <a href="{{ route('home') }}" aria-label="MabiGo home"><img src="{{ asset('images/mabigo/mabigo-logo-horizontal-white.svg') }}" alt="MabiGo" width="120" height="35" class="h-9 w-auto"></a>
            <nav class="flex text-sm font-medium" aria-label="Legal pages">
                @foreach (['legal.privacy' => 'Privacy', 'legal.terms' => 'Terms'] as $route => $label)
                    <a href="{{ route($route) }}" @if (request()->routeIs($route)) aria-current="page" @endif class="flex min-h-11 items-center rounded-xl px-4 {{ request()->routeIs($route) ? 'bg-white/10' : 'text-white/80 hover:text-white' }}">{{ $label }}</a>
                @endforeach
            </nav>
        </div>
        <div class="mx-auto max-w-4xl px-4 pb-20 pt-10">
            <h1 class="text-3xl font-bold tracking-tight sm:text-4xl">{{ $title }}</h1>
            <p class="mt-2 text-sm text-white/75">Municipality of Mabinay, Negros Oriental. Last updated {{ $updated }}</p>
        </div>
    </header>
    <main class="mx-auto -mt-12 max-w-4xl px-4 pb-12">
        <div class="rounded-3xl border border-line bg-white p-6 shadow-card sm:p-10">
            @unless (\App\Support\Settings::bool('legal_approved'))
                <x-admin.alert tone="warning">Draft for review by the LGU of Mabinay and its Data Protection Officer before public release.</x-admin.alert>
            @endunless
            <article class="max-w-[68ch] space-y-4 leading-relaxed text-slate-700 [&_a]:font-semibold [&_a]:text-pink [&_h2]:mt-9 [&_h2]:text-xl [&_h2]:font-semibold [&_h2]:text-navy [&_li]:ml-5 [&_li]:list-disc [&_li]:pl-1 [&_strong]:text-navy [&_ul]:space-y-2">
                {{ $slot }}
            </article>
        </div>
    </main>
    <footer class="flex justify-center border-t border-line bg-white py-3">
        <x-eaj-credit />
    </footer>
</body>
</html>
