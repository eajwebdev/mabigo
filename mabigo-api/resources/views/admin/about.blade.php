<x-layouts.admin title="About">
    <div class="mx-auto grid max-w-4xl gap-5 md:grid-cols-2">
        <section class="on-navy relative flex flex-col justify-between overflow-hidden rounded-3xl bg-navy p-8 text-white">
            <x-route-art class="pointer-events-none absolute inset-0 size-full opacity-80" />
            <img src="{{ asset('images/mabigo/mabigo-logo-horizontal-white.svg') }}" alt="MabiGo" width="165" height="48" class="relative h-12 w-auto self-start" data-mabigo-logo>
            <div class="relative mt-40">
                <p class="text-2xl font-bold leading-snug">Habal-habal and pedicab booking for Mabinay</p>
                <p class="mt-2 text-white/75">Municipality of Mabinay, Negros Oriental</p>
                <p class="mt-6 text-sm text-white/60">MabiGo version {{ config('app.version', '0.10') }}</p>
            </div>
        </section>

        <x-admin.card>
            <div class="flex h-full flex-col items-center justify-center py-6 text-center">
                <a href="{{ config('mabigo.eaj_facebook_url') }}" target="_blank" rel="noopener" title="EAJ Web Development Services on Facebook" data-eaj-credit>
                    <img src="{{ asset('images/eaj/eaj-logo-full-on-light.png') }}" alt="EAJ Web Development Services" class="h-28 w-auto">
                </a>
                <p class="mt-6 text-lg font-semibold">A project of the LGU of Mabinay, an initiative of the Municipal Mayor</p>
                <p class="mt-1 text-ink-soft">Developed by EAJ Web Development Services</p>
                <p class="mt-3 text-ink-soft">Edwin Abril Jr., Lead Developer</p>
                <a href="mailto:{{ config('mabigo.eaj_email') }}" class="link mt-1 inline-flex min-h-11 items-center" data-eaj-email>{{ config('mabigo.eaj_email') }}</a>
                <a href="{{ config('mabigo.eaj_facebook_url') }}" target="_blank" rel="noopener" class="btn btn-primary mt-6 min-h-12 px-6" data-eaj-credit>
                    Visit EAJ on Facebook
                </a>
            </div>
        </x-admin.card>
    </div>
</x-layouts.admin>
