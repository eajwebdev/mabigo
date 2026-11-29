{{--
    EAJ credit (mandatory, Brief section 7).
    Usage: <x-eaj-credit />  or  <x-eaj-credit variant="dark" /> on navy backgrounds.
    Always opens EAJ's Facebook page in a new tab.
--}}
@props(['variant' => 'light'])

@php
    $mark = $variant === 'dark' ? 'eaj-mark-on-dark.png' : 'eaj-mark-on-light.png';
    $text = $variant === 'dark' ? 'text-white/80 hover:text-white' : 'text-slate-brand hover:text-navy';
@endphp

<a
    href="{{ config('mabigo.eaj_facebook_url') }}"
    target="_blank"
    rel="noopener"
    title="Visit EAJ Web Development Services on Facebook"
    data-eaj-credit
    {{ $attributes->merge(['class' => "inline-flex items-center gap-2 rounded-lg px-2 py-1 text-sm transition-colors focus:outline-none focus-visible:ring-2 focus-visible:ring-pink {$text}"]) }}
>
    <img
        src="{{ asset('images/eaj/'.$mark) }}"
        alt="EAJ Web Development Services logo"
        width="40"
        height="24"
        class="h-6 w-auto"
        loading="lazy"
    >
    <span>Powered by <span class="font-semibold">EAJ Web Development Services</span></span>
</a>
