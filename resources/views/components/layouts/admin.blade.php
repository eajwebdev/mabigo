<!DOCTYPE html>
<html lang="en" class="h-full">
<head>
    <x-layouts.head :title="$title ?? null" />
    @livewireStyles
</head>
<body class="flex min-h-full flex-col bg-slate-50 font-sans text-navy antialiased">
    <header class="border-b border-slate-200 bg-white">
        <div class="mx-auto flex h-16 max-w-7xl items-center justify-between px-4 sm:px-6">
            <a href="{{ route('admin.dashboard') }}" class="flex items-center gap-3" aria-label="MabiGo Admin home">
                <img
                    src="{{ asset('images/mabigo/mabigo-logo-horizontal-notag.svg') }}"
                    alt="MabiGo"
                    width="137"
                    height="40"
                    class="h-10 w-auto"
                    data-mabigo-logo
                >
                <span class="rounded-md bg-navy px-2 py-0.5 text-xs font-semibold uppercase tracking-wider text-white">Admin</span>
            </a>
            <span class="hidden text-sm text-slate-brand sm:block">Municipality of Mabinay</span>
        </div>
    </header>

    <main class="flex-1">
        <div class="mx-auto max-w-7xl px-4 py-8 sm:px-6">
            {{ $slot }}
        </div>
    </main>

    <footer class="border-t border-slate-200 bg-white">
        <div class="mx-auto flex max-w-7xl flex-col items-center justify-between gap-2 px-4 py-4 text-sm text-slate-brand sm:flex-row sm:px-6">
            <span>&copy; {{ now()->year }} MabiGo &middot; LGU of Mabinay, Negros Oriental</span>
            <x-eaj-credit />
        </div>
    </footer>

    @livewireScripts
</body>
</html>
