<x-layouts.admin title="About">
    <div class="mx-auto max-w-2xl">
        <x-admin.card>
            <div class="flex flex-col items-center text-center">
                <img src="{{ asset('images/mabigo/mabigo-logo-horizontal-notag.svg') }}" alt="MabiGo" width="206" height="60" class="h-14 w-auto" data-mabigo-logo>
                <p class="mt-2 text-sm text-slate-brand">Habal-habal &amp; Pedicab booking · Municipality of Mabinay, Negros Oriental</p>

                <hr class="my-8 w-full border-slate-200">

                <a href="{{ config('mabigo.eaj_facebook_url') }}" target="_blank" rel="noopener" title="EAJ Web Development Services on Facebook" data-eaj-credit>
                    <img src="{{ asset('images/eaj/eaj-logo-full-on-light.png') }}" alt="EAJ Web Development Services" class="h-28 w-auto">
                </a>
                <p class="mt-6 text-lg font-semibold">Built and donated to the LGU of Mabinay by EAJ Web Development Services</p>
                <p class="mt-1 text-slate-brand">Edwin Abril Jr., Lead Developer</p>
                <a href="{{ config('mabigo.eaj_facebook_url') }}" target="_blank" rel="noopener" class="mt-6 inline-flex min-h-12 items-center rounded-lg bg-pink px-6 font-semibold text-white hover:bg-pink-bright" data-eaj-credit>
                    Visit EAJ on Facebook
                </a>
                <p class="mt-8 text-xs text-slate-brand">MabiGo version {{ config('app.version', '0.4') }}</p>
            </div>
        </x-admin.card>
    </div>
</x-layouts.admin>
