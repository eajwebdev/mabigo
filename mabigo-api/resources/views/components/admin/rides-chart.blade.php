@props(['days'])
{{-- Stacked columns, one per day: completed + not completed. Colours validated for colour-blind viewers. --}}
@php
    $max = max(1, collect($days)->max(fn ($d) => $d['completed'] + $d['other']));
    $step = collect([1, 2, 5, 10, 20, 50, 100, 200, 500, 1000])->first(fn ($s) => $max / $s <= 4) ?? 1000;
    $top = (int) ceil($max / $step) * $step;
    $ticks = range(0, $top, $step);
    $w = 340; $h = 210; $left = 28; $bottom = 24; $plot = $h - $bottom - 8;
    $band = ($w - $left) / max(1, count($days)); $bar = min(14, $band - 6);
    $y = fn ($v) => 8 + $plot - ($v / $top) * $plot;
    $round = fn ($x, $yTop, $height) => $height <= 0 ? '' : sprintf('M%.1f %.1fv-%.1fq0-%.1f %.1f-%.1fh%.1fq%.1f 0 %.1f %.1fv%.1fz', $x, $yTop + $height, max(0, $height - 4), min(4, $height), min(4, $height), min(4, $height), $bar - 2 * min(4, $height), min(4, $height), min(4, $height), min(4, $height), max(0, $height - 4));
    $completed = collect($days)->sum('completed'); $all = $completed + collect($days)->sum('other');
@endphp
<div x-data="{ tip: null }" class="relative">
    <div class="flex flex-wrap items-end justify-between gap-2">
        <p><span class="text-3xl font-bold tracking-tight">{{ number_format($all) }}</span> <span class="text-sm text-ink-soft">rides booked</span></p>
        <div class="flex gap-4 text-xs text-ink-soft">
            <span class="inline-flex items-center gap-1.5"><span class="size-2.5 rounded-xs bg-chart-1"></span>Completed</span>
            <span class="inline-flex items-center gap-1.5"><span class="size-2.5 rounded-xs bg-chart-2"></span>Not completed</span>
        </div>
    </div>
    <svg viewBox="0 0 {{ $w }} {{ $h }}" class="mt-4 w-full overflow-visible" role="img" aria-label="Rides per day for the last 14 days: {{ $completed }} completed of {{ $all }} booked">
        @foreach ($ticks as $t)
            <line x1="{{ $left }}" x2="{{ $w }}" y1="{{ $y($t) }}" y2="{{ $y($t) }}" stroke="#e4e7f0" stroke-width="1"/>
            <text x="{{ $left - 8 }}" y="{{ $y($t) + 3.5 }}" text-anchor="end" font-size="10" fill="#55617a">{{ $t }}</text>
        @endforeach
        @foreach ($days as $i => $d)
            @php
                $x = $left + $band * $i + ($band - $bar) / 2; $total = $d['completed'] + $d['other'];
                $hc = ($d['completed'] / $top) * $plot; $ho = ($d['other'] / $top) * $plot; $gap = $hc > 0 && $ho > 0 ? 2 : 0;
            @endphp
            @if ($d['other'] > 0)
                @if ($hc > 0)<rect x="{{ $x }}" y="{{ $y($d['completed']) }}" width="{{ $bar }}" height="{{ $hc }}" fill="#d81b60"/>@endif
                <path d="{{ $round($x, $y($total), max(0, $ho - $gap)) }}" fill="#3b4fa8"/>
            @elseif ($hc > 0)
                <path d="{{ $round($x, $y($d['completed']), $hc) }}" fill="#d81b60"/>
            @endif
            @if ($i % 3 === 1)<text x="{{ $x + $bar / 2 }}" y="{{ $h - 6 }}" text-anchor="middle" font-size="10" fill="#55617a">{{ $d['date']->format('M j') }}</text>@endif
            <rect x="{{ $left + $band * $i }}" y="0" width="{{ $band }}" height="{{ $h - $bottom }}" fill="transparent" tabindex="0" role="listitem" aria-label="{{ $d['date']->format('M j') }}: {{ $d['completed'] }} completed, {{ $d['other'] }} not completed"
                  @mouseenter="tip = @js(['day' => $d['date']->format('D, M j'), 'c' => $d['completed'], 'o' => $d['other'], 'x' => ($left + $band * ($i + 0.5)) / $w * 100])" @mouseleave="tip = null" @focus="tip = @js(['day' => $d['date']->format('D, M j'), 'c' => $d['completed'], 'o' => $d['other'], 'x' => ($left + $band * ($i + 0.5)) / $w * 100])" @blur="tip = null"/>
        @endforeach
    </svg>
    <div x-show="tip" x-cloak class="pointer-events-none absolute top-14 z-10 w-40 rounded-xl bg-navy px-3 py-2 text-xs text-white shadow-pop" :style="tip ? `left:clamp(0px, calc(${tip.x}% - 80px), calc(100% - 160px))` : ''">
        <p class="font-semibold" x-text="tip?.day"></p>
        <p class="mt-1 flex justify-between gap-3"><span class="text-white/75">Completed</span><span x-text="tip?.c"></span></p>
        <p class="flex justify-between gap-3"><span class="text-white/75">Not completed</span><span x-text="tip?.o"></span></p>
    </div>
    <details class="mt-3 text-sm">
        <summary class="inline-flex min-h-9 items-center text-xs font-medium text-ink-soft hover:text-navy">Show as table</summary>
        <table class="mt-2 w-full text-left text-xs">
            <thead class="text-ink-soft"><tr><th class="py-1 font-medium">Day</th><th class="py-1 text-right font-medium">Completed</th><th class="py-1 text-right font-medium">Not completed</th></tr></thead>
            <tbody>@foreach ($days as $d)<tr class="border-t border-line"><td class="py-1">{{ $d['date']->format('M j') }}</td><td class="py-1 text-right tabular-nums">{{ $d['completed'] }}</td><td class="py-1 text-right tabular-nums">{{ $d['other'] }}</td></tr>@endforeach</tbody>
        </table>
    </details>
</div>
