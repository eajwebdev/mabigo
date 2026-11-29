<div class="flex w-full flex-col items-center">
    <div class="w-full max-w-sm rounded-2xl bg-white p-8 shadow-xl">
        <img src="{{ asset('images/mabigo/mabigo-logo-horizontal-notag.svg') }}" alt="MabiGo" width="165" height="48" class="mx-auto h-12 w-auto" data-mabigo-logo>
        <h1 class="mt-6 text-center text-lg font-semibold">LGU Admin sign-in</h1>
        <p class="mt-1 text-center text-sm text-slate-brand">Municipality of Mabinay</p>

        <form wire:submit="login" class="mt-6 space-y-4">
            <div>
                <label for="email" class="block text-sm font-medium">Email</label>
                <input wire:model="email" id="email" type="email" autocomplete="username" required autofocus
                       class="mt-1 block w-full rounded-lg border-slate-300 px-3 py-2.5 text-base shadow-sm focus:border-pink focus:ring-pink">
                @error('email') <p class="mt-1 text-sm text-red-600">{{ $message }}</p> @enderror
            </div>
            <div>
                <label for="password" class="block text-sm font-medium">Password</label>
                <input wire:model="password" id="password" type="password" autocomplete="current-password" required
                       class="mt-1 block w-full rounded-lg border-slate-300 px-3 py-2.5 text-base shadow-sm focus:border-pink focus:ring-pink">
                @error('password') <p class="mt-1 text-sm text-red-600">{{ $message }}</p> @enderror
            </div>
            <label class="flex items-center gap-2 text-sm text-slate-brand">
                <input wire:model="remember" type="checkbox" class="rounded border-slate-300 text-pink focus:ring-pink"> Keep me signed in
            </label>
            <button type="submit" class="flex w-full items-center justify-center rounded-lg bg-pink px-4 py-3 font-semibold text-white hover:bg-pink-bright focus:outline-none focus-visible:ring-2 focus-visible:ring-pink focus-visible:ring-offset-2" wire:loading.attr="disabled">
                <span wire:loading.remove wire:target="login">Sign in</span>
                <span wire:loading wire:target="login">Signing in…</span>
            </button>
        </form>
    </div>

    {{-- EAJ credit under the login card (Brief section 7) --}}
    <div class="mt-6">
        <x-eaj-credit variant="dark" />
    </div>
</div>
