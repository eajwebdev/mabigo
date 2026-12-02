<!DOCTYPE html>
<html lang="en" class="h-full">
<head>
    <x-layouts.head :title="$title ?? null" />
    @livewireStyles
</head>
<body class="min-h-full bg-navy font-sans text-navy antialiased">
    {{ $slot }}
    @livewireScripts
</body>
</html>
