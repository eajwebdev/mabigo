<div class="grid min-h-screen lg:grid-cols-[1.1fr_1fr]">
    {{-- Brand panel --}}
    <div class="on-navy relative hidden overflow-hidden bg-navy p-12 text-white lg:flex lg:flex-col xl:p-16">
        <x-route-art class="pointer-events-none absolute inset-x-0 top-0 h-[56%] w-full" />
        <a href="{{ route('home') }}" class="relative w-fit" aria-label="MabiGo public site"><img src="{{ asset('images/mabigo/mabigo-logo-horizontal-white.svg') }}" alt="MabiGo" width="165" height="48" class="h-11 w-auto"></a>
        <div class="relative mt-auto max-w-lg">
            <h2 class="text-4xl font-bold leading-tight tracking-tight xl:text-5xl">Every ride in Mabinay, safely accounted for.</h2>
            <ul class="mt-8 space-y-4 text-white/85">
                @foreach ([['shield-check', 'Check and approve drivers before they work'], ['map', 'See every online driver on one live map'], ['siren', 'Answer SOS alerts as they come in']] as [$icon, $text])
                    <li class="flex items-center gap-3"><span class="flex size-10 items-center justify-center rounded-xl bg-white/10"><x-icon :name="$icon" /></span>{{ $text }}</li>
                @endforeach
            </ul>
        </div>
    </div>

    {{-- Sign-in --}}
    <div class="flex flex-col items-center justify-center bg-navy px-4 py-10 lg:bg-canvas">
        <div class="w-full max-w-md rounded-3xl bg-white p-7 shadow-pop sm:p-9">
            <img src="{{ asset('images/mabigo/mabigo-logo-horizontal-notag.svg') }}" alt="MabiGo" width="165" height="48" class="h-11 w-auto" data-mabigo-logo>
            <h1 class="mt-7 text-2xl font-bold tracking-tight">LGU Admin sign-in</h1>
            <p class="mt-1 text-sm text-ink-soft">Municipality of Mabinay, Negros Oriental</p>

            <form wire:submit="login" class="mt-7 space-y-5" x-data="{ show: false }">
                <div>
                    <label for="email" class="block text-sm font-medium">Email</label>
                    <input wire:model="email" id="email" type="email" autocomplete="username" required autofocus class="field mt-1.5 min-h-12 text-base">
                    @error('email') <p class="mt-1.5 flex items-center gap-1.5 text-sm text-red-700" role="alert"><x-icon name="alert" class="size-4" />{{ $message }}</p> @enderror
                </div>
                <div>
                    <label for="password" class="block text-sm font-medium">Password</label>
                    <div class="relative mt-1.5">
                        <input wire:model="password" id="password" :type="show ? 'text' : 'password'" type="password" autocomplete="current-password" required class="field min-h-12 pr-20 text-base">
                        <button type="button" class="absolute inset-y-0 right-0 min-w-16 rounded-r-xl px-3 text-sm font-semibold text-ink-soft hover:text-navy" @click="show = ! show" :aria-pressed="show" x-text="show ? 'Hide' : 'Show'">Show</button>
                    </div>
                    @error('password') <p class="mt-1.5 flex items-center gap-1.5 text-sm text-red-700" role="alert"><x-icon name="alert" class="size-4" />{{ $message }}</p> @enderror
                </div>
                <label class="flex min-h-11 items-center gap-3 text-sm">
                    <input wire:model="remember" type="checkbox" class="check"> Keep me signed in
                </label>
                <button type="submit" class="btn btn-primary min-h-12 w-full text-base" wire:loading.attr="disabled">
                    <span wire:loading.remove wire:target="login">Sign in</span>
                    <span wire:loading wire:target="login">Signing in…</span>
                </button>
            </form>
        </div>

        {{-- EAJ credit under the login card (Brief section 7) --}}
        <div class="mt-6 lg:hidden"><x-eaj-credit variant="dark" /></div>
        <div class="mt-6 hidden lg:block"><x-eaj-credit /></div>
    </div>
</div>
