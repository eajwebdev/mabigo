<!DOCTYPE html>
<html lang="en" class="h-full">
<head>
    <x-layouts.head title="Sign in" />
</head>
<body class="flex min-h-full flex-col items-center justify-center bg-navy px-4 py-12 font-sans text-navy antialiased">
    <div class="w-full max-w-sm rounded-2xl bg-white p-8 shadow-xl">
        <img
            src="{{ asset('images/mabigo/mabigo-logo-horizontal-notag.svg') }}"
            alt="MabiGo"
            width="165"
            height="48"
            class="mx-auto h-12 w-auto"
            data-mabigo-logo
        >
        <h1 class="mt-6 text-center text-lg font-semibold">Admin sign-in</h1>
        <p class="mt-2 text-center text-sm text-slate-brand">
            Sign-in is enabled in the admin panel build step.
        </p>
    </div>

    {{-- EAJ credit under the login card (Brief section 7) --}}
    <div class="mt-6">
        <x-eaj-credit variant="dark" />
    </div>
</body>
</html>
