<div wire:poll.30s>
    <x-admin.page-header title="Dashboard" subtitle="Habal-habal & Pedicab booking for the Municipality of Mabinay." />

    <div class="grid grid-cols-2 gap-4 lg:grid-cols-4">
        <x-admin.stat label="Pending approvals" :value="$pending" :href="route('admin.approvals')" tone="amber" />
        <x-admin.stat label="Drivers online now" :value="$online" :href="route('admin.live-map')" tone="green" />
        <x-admin.stat label="Rides today" :value="$ridesToday" :href="route('admin.rides', ['date' => today()->toDateString()])" />
        <x-admin.stat label="Open SOS" :value="$openSos" :href="route('admin.sos')" :tone="$openSos ? 'red' : 'navy'" />
    </div>

    @if ($expiring)
        <a href="{{ route('admin.drivers', ['expiring' => 1]) }}" wire:navigate class="mt-4 flex items-center gap-2 rounded-xl border border-amber-200 bg-amber-50 px-4 py-3 text-sm text-amber-900">
            <span class="font-semibold">{{ $expiring }}</span> approved driver(s) have a license expiring within 30 days.
        </a>
    @endif

    <div class="mt-6 grid gap-6 lg:grid-cols-5">
        <x-admin.card title="Live drivers" class="lg:col-span-3" :padding="false">
            <x-slot:actions><a href="{{ route('admin.live-map') }}" wire:navigate class="text-sm font-medium text-pink hover:underline">Open Live Map</a></x-slot:actions>
            <div wire:ignore data-live-map data-endpoint="{{ route('admin.data.live') }}" data-detail-endpoint="{{ route('admin.data.live.driver', ['driver' => '__ID__']) }}">
                <div data-map class="h-80 w-full rounded-b-2xl"></div>
                <p data-count class="px-5 py-2 text-xs text-slate-brand"></p>
                <div data-panel class="hidden"><span data-p-name></span><span data-p-state></span><span data-p-updated></span><div data-p-body></div></div>
            </div>
        </x-admin.card>

        <x-admin.card title="Recent rides" class="lg:col-span-2" :padding="false">
            <ul class="divide-y divide-slate-100">
                @forelse ($recentRides as $ride)
                    <li>
                        <a href="{{ route('admin.rides.show', $ride) }}" wire:navigate class="flex items-center justify-between gap-3 px-5 py-3 hover:bg-slate-50">
                            <div class="min-w-0">
                                <p class="font-medium">{{ $ride->code }} <span class="text-xs text-slate-brand">· {{ $ride->vehicle_type->label() }}</span></p>
                                <p class="truncate text-xs text-slate-brand">{{ $ride->guest?->name }} → {{ $ride->driver?->displayName() ?? 'no driver yet' }}</p>
                            </div>
                            <div class="text-right">
                                <x-admin.badge :status="$ride->status" />
                                <p class="mt-1 text-xs text-slate-brand">{{ $ride->created_at->diffForHumans() }}</p>
                            </div>
                        </a>
                    </li>
                @empty
                    <li class="px-5 py-8 text-center text-sm text-slate-brand">No rides yet.</li>
                @endforelse
            </ul>
        </x-admin.card>
    </div>
</div>
