<div>
    <x-admin.page-header :title="'Ride '.$r->code" :subtitle="$r->vehicle_type->label().' · '.$r->passenger_count.' passenger(s) · '.$r->created_at->format('M j, Y g:i A')">
        <x-admin.badge :status="$r->status" class="text-sm" />
    </x-admin.page-header>

    <div class="grid gap-6 lg:grid-cols-3">
        <div class="lg:col-span-2">
            <div wire:ignore data-static-map data-json="{{ $mapJson }}" class="h-96 w-full overflow-hidden rounded-2xl border border-slate-200"></div>
            <p class="mt-2 text-xs text-slate-brand">Green pin: pickup · pink pin: drop-off · pink line: driver's trip breadcrumb.</p>
        </div>
        <x-admin.card title="Timeline">
            <ol class="space-y-3 text-sm">
                @foreach ($timeline as [$label, $at])
                    <li class="flex justify-between gap-3"><span class="font-medium">{{ $label }}</span><span class="text-slate-brand">{{ $at->format('g:i:s A') }}</span></li>
                @endforeach
            </ol>
            @if ($r->cancel_reason)<p class="mt-3 text-sm text-slate-brand">Reason: {{ $r->cancel_reason }}</p>@endif
        </x-admin.card>

        <x-admin.card title="Passenger (guest)">
            <dl class="space-y-2 text-sm">
                <div class="flex justify-between"><dt class="text-slate-brand">Name</dt><dd class="font-medium">{{ $r->guest?->name }}</dd></div>
                <div class="flex justify-between"><dt class="text-slate-brand">Phone</dt><dd class="font-medium">{{ \App\Support\PhoneNumber::display($r->guest?->phone) }}</dd></div>
                <div class="flex justify-between"><dt class="text-slate-brand">No-shows</dt><dd class="font-medium">{{ $r->guest?->no_show_count }}</dd></div>
                <div class="flex justify-between"><dt class="text-slate-brand">Pickup</dt><dd class="text-right font-medium">{{ $r->pickup_address }}<br><span class="text-slate-brand">{{ $r->pickup_details }}</span></dd></div>
                <div class="flex justify-between"><dt class="text-slate-brand">Drop-off</dt><dd class="text-right font-medium">{{ $r->dropoffPlace?->name ?? $r->dropoffBarangay?->name }}<br><span class="text-slate-brand">{{ $r->dropoff_details }}</span></dd></div>
                <div class="flex justify-between"><dt class="text-slate-brand">Note</dt><dd class="font-medium">{{ $r->note ?: '—' }}</dd></div>
            </dl>
        </x-admin.card>
        <x-admin.card title="Driver">
            @if ($r->driver)
                <a href="{{ route('admin.drivers.show', $r->driver) }}" wire:navigate class="font-semibold hover:text-pink">{{ $r->driver->displayName() }}</a>
                <p class="text-sm text-slate-brand">{{ $r->driver->vehicleNumber() }} · {{ \App\Support\PhoneNumber::display($r->driver->user?->phone) }}</p>
            @else
                <p class="text-sm text-slate-brand">No driver assigned.</p>
            @endif
            <p class="mt-3 text-sm"><span class="text-slate-brand">Fare estimate:</span> <span class="font-semibold">{{ $r->fare_estimate ? '₱'.number_format($r->fare_estimate, 2) : '—' }}</span> ({{ $r->est_distance_km }} km)</p>
            @if ($r->rating)<p class="mt-2 text-sm"><span class="text-amber-600">{{ str_repeat('★', $r->rating->score) }}</span> {{ $r->rating->comment }}</p>@endif
        </x-admin.card>
        <x-admin.card title="Offers" :padding="false">
            <ul class="divide-y divide-slate-100 text-sm">
                @forelse ($r->offers as $offer)
                    <li class="flex justify-between px-5 py-2"><span>{{ $offer->driver?->displayName() }} · {{ $offer->distance_km }} km</span><x-admin.badge :status="$offer->response" /></li>
                @empty
                    <li class="px-5 py-3 text-slate-brand">No offers.</li>
                @endforelse
            </ul>
        </x-admin.card>
        @if ($r->reports->isNotEmpty() || $r->sosAlerts->isNotEmpty())
            <x-admin.card title="Reports & SOS" class="lg:col-span-3" :padding="false">
                <ul class="divide-y divide-slate-100 text-sm">
                    @foreach ($r->sosAlerts as $sos)<li class="flex justify-between px-5 py-2 text-red-700"><span>SOS by {{ $sos->raised_by->value }} · {{ $sos->created_at->format('g:i A') }}</span><x-admin.badge :status="$sos->status" /></li>@endforeach
                    @foreach ($r->reports as $rep)<li class="flex justify-between px-5 py-2"><span>{{ $rep->type->label() }} by {{ $rep->reporter->value }} · {{ $rep->details }}</span><x-admin.badge :status="$rep->status" /></li>@endforeach
                </ul>
            </x-admin.card>
        @endif
    </div>
</div>
