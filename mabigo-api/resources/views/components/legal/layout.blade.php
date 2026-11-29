<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="utf-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>{{ $title }} · MabiGo</title>
    <link rel="icon" href="{{ asset('favicon.ico') }}" sizes="any">
    <link rel="icon" href="{{ asset('favicon.svg') }}" type="image/svg+xml">
    @vite(['resources/css/app.css'])
</head>
<body class="bg-slate-50 font-sans text-navy antialiased">
    <header class="border-b border-slate-200 bg-white">
        <div class="mx-auto flex max-w-3xl items-center justify-between px-4 py-4">
            <img src="{{ asset('images/mabigo/mabigo-logo-horizontal-notag.svg') }}" alt="MabiGo" class="h-9 w-auto">
            <nav class="flex gap-4 text-sm font-medium"><a href="{{ route('legal.privacy') }}" class="hover:text-pink">Privacy</a><a href="{{ route('legal.terms') }}" class="hover:text-pink">Terms</a></nav>
        </div>
    </header>
    <main class="mx-auto max-w-3xl px-4 py-8">
        <h1 class="text-3xl font-bold">{{ $title }}</h1>
        <p class="mt-1 text-sm text-slate-brand">Municipality of Mabinay, Negros Oriental · Last updated {{ $updated }}</p>
        @unless (\App\Support\Settings::bool('legal_approved'))
            <div class="mt-4 rounded-lg border border-amber-200 bg-amber-50 px-4 py-3 text-sm text-amber-900">
                Draft for review by the LGU of Mabinay and its Data Protection Officer before public release.
            </div>
        @endunless
        <article class="prose-mabigo mt-6 space-y-4 leading-relaxed [&_h2]:mt-8 [&_h2]:text-xl [&_h2]:font-semibold [&_li]:ml-5 [&_li]:list-disc">
            {{ $slot }}
        </article>
    </main>
    <footer class="flex justify-center border-t border-slate-200 bg-white py-4">
        <x-eaj-credit />
    </footer>
</body>
</html>
