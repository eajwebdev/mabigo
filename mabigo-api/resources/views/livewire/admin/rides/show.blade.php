<div>
    <x-admin.page-header :title="'Ride '.$r->code" :subtitle="$r->vehicle_type->label().', '.$r->passenger_count.' '.\Illuminate\Support\Str::plural('passenger', $r->passenger_count).', '.$r->created_at->format('M j, Y g:i A')" :back="route('admin.rides')" back-label="All rides">
        <x-admin.badge :status="$r->status" class="text-sm" />
    </x-admin.page-header>

    <div class="grid gap-5 lg:grid-cols-3">
        <x-admin.card class="overflow-hidden lg:col-span-2" :padding="false">
            <div wire:ignore data-static-map data-json="{{ $mapJson }}" class="h-96 w-full"></div>
            <div class="flex flex-wrap gap-x-5 gap-y-1 px-5 py-3 text-sm text-ink-soft">
                <span class="inline-flex items-center gap-1.5"><span class="size-3 rounded-full bg-success"></span>Pickup</span>
                <span class="inline-flex items-center gap-1.5"><span class="size-3 rounded-full bg-pink"></span>Drop-off</span>
                <span class="inline-flex items-center gap-1.5"><span class="h-1 w-5 rounded-full bg-pink"></span>Driver's recorded route</span>
            </div>
        </x-admin.card>

        <x-admin.card title="Timeline" icon="clock">
            <ol class="text-sm">
                @foreach ($timeline as [$label, $at])
                    <li class="relative flex gap-3 pb-5 last:pb-0">
                        @unless ($loop->last)<span class="absolute left-[0.4375rem] top-4 h-full w-0.5 bg-line" aria-hidden="true"></span>@endunless
                        <span class="relative mt-1 size-4 shrink-0 rounded-full border-4 border-white ring-2 {{ $loop->last ? 'bg-pink ring-pink' : 'bg-navy ring-navy' }}" aria-hidden="true"></span>
                        <span class="flex flex-1 justify-between gap-3"><span class="font-medium">{{ $label }}</span><span class="tabular-nums text-ink-soft">{{ $at->format('g:i:s A') }}</span></span>
                    </li>
                @endforeach
            </ol>
            @if ($r->cancel_reason)<p class="mt-4 rounded-xl bg-slate-50 px-3 py-2 text-sm"><span class="text-ink-soft">Reason:</span> {{ $r->cancel_reason }}</p>@endif
        </x-admin.card>

        <x-admin.card title="Passenger (guest)" icon="user">
            <x-admin.facts :items="[
                'Name' => $r->guest?->name,
                'Phone' => \App\Support\PhoneNumber::display($r->guest?->phone),
                'No-shows' => $r->guest?->no_show_count,
                'Pickup' => trim($r->pickup_address.($r->pickup_details ? ', '.$r->pickup_details : ''), ', '),
                'Drop-off' => trim(($r->dropoffPlace?->name ?? $r->dropoffBarangay?->name).($r->dropoff_details ? ', '.$r->dropoff_details : ''), ', '),
                'Note' => $r->note,
            ]" />
        </x-admin.card>
        <x-admin.card title="Driver" icon="id-card">
            @if ($r->driver)
                <a href="{{ route('admin.drivers.show', $r->driver) }}" wire:navigate class="group flex items-center gap-3">
                    <x-admin.avatar :name="$r->driver->displayName()" :photo="$r->driver->photo_path" class="size-12" />
                    <span><span class="block font-semibold group-hover:text-pink">{{ $r->driver->displayName() }}</span><span class="block text-sm text-ink-soft">{{ $r->driver->vehicleNumber() }}, {{ \App\Support\PhoneNumber::display($r->driver->user?->phone) }}</span></span>
                </a>
            @else
                <p class="text-sm text-ink-soft">No driver assigned.</p>
            @endif
            <div class="mt-4 rounded-xl bg-slate-50 p-4">
                <p class="text-sm text-ink-soft">Fare estimate</p>
                <p class="text-2xl font-bold">{{ $r->fare_estimate ? '₱'.number_format($r->fare_estimate, 2) : '—' }}</p>
                @if ($r->est_distance_km)<p class="text-sm text-ink-soft">{{ $r->est_distance_km }} km, paid in cash</p>@endif
            </div>
            @if ($r->rating)<div class="mt-4"><x-admin.stars :score="$r->rating->score" /><p class="mt-1 text-sm">{{ $r->rating->comment }}</p></div>@endif
        </x-admin.card>
        <x-admin.card title="Offers sent" icon="inbox" :padding="false">
            <ul class="divide-y divide-line text-sm">
                @forelse ($r->offers as $offer)
                    <li class="flex items-center justify-between gap-3 px-5 py-2.5"><span>{{ $offer->driver?->displayName() }}<span class="block text-xs text-ink-soft">{{ $offer->distance_km }} km away</span></span><x-admin.badge :status="$offer->response" /></li>
                @empty
                    <li class="px-5 py-4 text-ink-soft">No offers were sent.</li>
                @endforelse
            </ul>
        </x-admin.card>
        @if ($r->reports->isNotEmpty() || $r->sosAlerts->isNotEmpty())
            <x-admin.card title="Reports and SOS" icon="flag" class="lg:col-span-3" :padding="false">
                <ul class="divide-y divide-line text-sm">
                    @foreach ($r->sosAlerts as $sos)<li class="flex items-center justify-between gap-3 px-5 py-2.5 font-medium text-red-800"><span>SOS by {{ $sos->raised_by->value }}, {{ $sos->created_at->format('g:i A') }}</span><x-admin.badge :status="$sos->status" /></li>@endforeach
                    @foreach ($r->reports as $rep)<li class="flex items-center justify-between gap-3 px-5 py-2.5"><span>{{ $rep->type->label() }} by {{ $rep->reporter->value }}: {{ $rep->details ?: 'no details' }}</span><x-admin.badge :status="$rep->status" /></li>@endforeach
                </ul>
            </x-admin.card>
        @endif
    </div>
</div>
