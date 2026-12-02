@props(['trip' => true])
{{-- Brand motif: a trip drawn on a street grid, from a pickup dot to the MabiGo pin. Decorative. --}}
<svg {{ $attributes }} viewBox="0 0 800 800" preserveAspectRatio="xMaxYMin slice" fill="none" aria-hidden="true">
    <g stroke="#fff" stroke-opacity=".06" stroke-width="14" stroke-linecap="round">
        <path d="M-40 180C160 150 300 260 520 220S860 120 900 90"/>
        <path d="M-40 430C200 470 380 380 560 420S820 520 900 500"/>
        <path d="M-40 700C180 640 420 720 640 660S860 700 900 690"/>
        <path d="M210-40C240 180 160 380 230 560S260 800 250 860"/>
        <path d="M560-40C520 160 600 320 560 480S600 760 590 860"/>
        <path d="M740-40C700 120 760 260 730 420"/>
    </g>
    @if ($trip)
    <path d="M226 548C200 440 300 420 420 408S560 420 566 330 540 210 700 160" stroke="#D81B60" stroke-opacity=".35" stroke-width="14" stroke-linecap="round"/>
    <path class="dash-move" d="M226 548C200 440 300 420 420 408S560 420 566 330 540 210 700 160" stroke="#FF3D7F" stroke-width="4" stroke-linecap="round" stroke-dasharray="4 24"/>
    <circle cx="226" cy="548" r="22" fill="#22C55E" fill-opacity=".2"/><circle cx="226" cy="548" r="9" fill="#22C55E" stroke="#fff" stroke-width="4"/>
    <g transform="translate(700 160)"><path d="M0 0C-11-17-34-34-34-62a34 34 0 1 1 68 0C34-34 11-17 0 0z" fill="#D81B60"/><circle cy="-62" r="13" fill="#fff"/></g>
    @endif
</svg>
