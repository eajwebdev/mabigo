@props(['title' => null, 'padding' => true])
<section {{ $attributes->merge(['class' => 'rounded-2xl border border-slate-200 bg-white shadow-sm']) }}>
    @if ($title)
        <header class="flex items-center justify-between border-b border-slate-100 px-5 py-3">
            <h3 class="font-semibold">{{ $title }}</h3>
            {{ $actions ?? '' }}
        </header>
    @endif
    <div @class(['p-5' => $padding])>{{ $slot }}</div>
</section>
