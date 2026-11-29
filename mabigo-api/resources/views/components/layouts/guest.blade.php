<!DOCTYPE html>
<html lang="en" class="h-full">
<head>
    <x-layouts.head :title="$title ?? null" />
    @livewireStyles
</head>
<body class="flex min-h-full flex-col items-center justify-center bg-navy px-4 py-12 font-sans text-navy antialiased">
    {{ $slot }}
    @livewireScripts
</body>
</html>
