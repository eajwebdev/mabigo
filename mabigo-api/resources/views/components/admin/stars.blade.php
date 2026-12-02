@props(['score'])
<span {{ $attributes->merge(['class' => 'inline-flex items-center gap-0.5']) }} role="img" aria-label="{{ $score }} of 5 stars">
    @for ($i = 1; $i <= 5; $i++)<x-icon name="star" class="size-4 {{ $i <= $score ? 'fill-amber-400 text-amber-500' : 'text-slate-300' }}" />@endfor
</span>
