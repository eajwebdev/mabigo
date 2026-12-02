<div wire:poll.30s>
    <x-admin.page-header title="Dashboard" subtitle="What is happening on Mabinay's roads right now.">
        <a href="{{ route('admin.approvals') }}" wire:navigate class="btn btn-ghost"><x-icon name="shield-check" class="size-4.5" />Review drivers</a>
        <a href="{{ route('admin.live-map') }}" wire:navigate class="btn btn-primary"><x-icon name="map" class="size-4.5" />Open Live Map</a>
    </x-admin.page-header>

    @if ($openSos)
        <x-admin.alert tone="error" icon="siren"><span class="font-semibold">{{ $openSos }} open SOS {{ \Illuminate\Support\Str::plural('alert', $openSos) }}.</span> Someone needs help. <a href="{{ route('admin.sos') }}" wire:navigate class="font-semibold underline">Respond now</a></x-admin.alert>
    @endif
    @if ($expiring)
        <x-admin.alert tone="warning"><span class="font-semibold">{{ $expiring }}</span> approved {{ \Illuminate\Support\Str::plural('driver', $expiring) }} with a license expiring within 30 days. <a href="{{ route('admin.drivers', ['expiring' => 1]) }}" wire:navigate class="font-semibold underline">See who</a></x-admin.alert>
    @endif

    @php $setupDone = collect($setup)->where('done', true)->count(); @endphp
    @if ($setupDone < count($setup))
        <section class="mb-5 overflow-hidden rounded-2xl border border-amber-200 bg-white shadow-card" data-setup-checklist x-data="{ open: true }">
            <button type="button" @click="open = !open" class="flex w-full items-center gap-3 px-5 py-4 text-left" :aria-expanded="open">
                <span class="flex size-10 shrink-0 items-center justify-center rounded-xl bg-amber-50 text-amber-700"><x-icon name="alert" /></span>
                <span class="min-w-0 flex-1">
                    <span class="block font-semibold text-navy">Finish setup before going live</span>
                    <span class="block text-sm text-ink-soft">{{ $setupDone }} of {{ count($setup) }} done. Passengers see these in the apps and on the public site.</span>
                </span>
                <span class="hidden h-2 w-32 overflow-hidden rounded-full bg-amber-100 sm:block" aria-hidden="true"><span class="block h-full rounded-full bg-amber-500" style="width: {{ round($setupDone / count($setup) * 100) }}%"></span></span>
                <x-icon name="chevron-right" class="size-5 text-slate-400 transition-transform" x-bind:class="open && 'rotate-90'" />
            </button>
            <ul x-show="open" x-collapse class="divide-y divide-line border-t border-line">
                @foreach ($setup as $item)
                    <li class="flex items-center gap-3 px-5 py-2.5">
                        @if ($item['done'])
                            <x-icon name="check-circle" class="size-5 shrink-0 text-green-700" />
                            <span class="flex-1 text-sm text-ink-soft line-through decoration-slate-300">{{ $item['label'] }}</span>
                        @else
                            <span class="size-5 shrink-0 rounded-full border-2 border-amber-400" aria-hidden="true"></span>
                            <span class="flex-1 text-sm font-medium">{{ $item['label'] }}</span>
                            <a href="{{ $item['href'] }}" class="btn btn-ghost min-h-9 px-3 text-xs">{{ $item['action'] }}</a>
                        @endif
                    </li>
                @endforeach
            </ul>
        </section>
    @endif

    <div class="grid grid-cols-2 gap-3 sm:gap-4 lg:grid-cols-4">
        <x-admin.stat label="Drivers online now" :value="$online" icon="users" :href="route('admin.live-map')" tone="green" :note="'of '.$approved.' approved'" />
        <x-admin.stat label="Rides today" :value="$ridesToday" icon="route" :href="route('admin.rides', ['date' => today()->toDateString()])" :note="$activeRides.' in progress'" tone="pink" />
        <x-admin.stat label="Pending approvals" :value="$pending" icon="shield-check" :href="route('admin.approvals')" tone="amber" :note="$pending ? 'waiting for review' : 'all caught up'" />
        <x-admin.stat label="Open SOS" :value="$openSos" icon="siren" :href="route('admin.sos')" :tone="$openSos ? 'red' : 'navy'" :note="$openSos ? 'respond now' : 'no emergencies'" />
    </div>

    <div class="mt-5 grid gap-5 xl:grid-cols-3">
        <x-admin.card title="Live drivers" icon="map" class="xl:col-span-2" :padding="false">
            <x-slot:actions>
                <div class="flex items-center gap-4 text-xs text-ink-soft">
                    @foreach (['#22C55E' => 'Idle', '#F59E0B' => 'Offered', '#D81B60' => 'On trip'] as $color => $label)
                        <span class="inline-flex items-center gap-1.5"><span class="size-2.5 rounded-full" style="background:{{ $color }}"></span>{{ $label }}</span>
                    @endforeach
                </div>
            </x-slot:actions>
            <div wire:ignore data-live-map data-endpoint="{{ route('admin.data.live') }}" data-detail-endpoint="{{ route('admin.data.live.driver', ['driver' => '__ID__']) }}">
                <div data-map class="h-96 w-full"></div>
                <p data-count class="px-5 py-3 text-sm font-medium"></p>
                <div data-panel class="hidden"><span data-p-name></span><span data-p-state></span><span data-p-updated></span><div data-p-body></div></div>
            </div>
        </x-admin.card>

        <x-admin.card title="Rides, last 14 days" icon="trending">
            <x-admin.rides-chart :days="$days" />
        </x-admin.card>
    </div>

    <div class="mt-5 grid gap-5 xl:grid-cols-3">
        <x-admin.card title="Recent rides" icon="route" class="xl:col-span-2" :padding="false">
            <x-slot:actions><a href="{{ route('admin.rides') }}" wire:navigate class="link text-sm">All rides</a></x-slot:actions>
            <ul class="divide-y divide-line">
                @forelse ($recentRides as $ride)
                    <li>
                        <a href="{{ route('admin.rides.show', $ride) }}" wire:navigate class="flex items-center gap-3 px-5 py-3 transition-colors hover:bg-slate-50">
                            <span class="flex size-10 shrink-0 items-center justify-center rounded-xl bg-slate-100 text-navy-deep"><x-icon :name="$ride->vehicle_type->value === 'pedicab' ? 'pedicab' : 'motorbike'" /></span>
                            <span class="min-w-0 flex-1">
                                <span class="block font-medium">{{ $ride->code }} <span class="font-normal text-ink-soft">{{ $ride->vehicle_type->label() }}</span></span>
                                <span class="block truncate text-sm text-ink-soft">{{ $ride->guest?->name }}, {{ $ride->driver ? 'with '.$ride->driver->displayName() : 'no driver yet' }}</span>
                            </span>
                            <span class="shrink-0 text-right">
                                <x-admin.badge :status="$ride->status" />
                                <span class="mt-1 block text-xs text-ink-soft">{{ $ride->created_at->diffForHumans(short: true) }}</span>
                            </span>
                        </a>
                    </li>
                @empty
                    <li><x-admin.empty icon="route" title="No rides yet" text="Bookings from the passenger app will appear here." /></li>
                @endforelse
            </ul>
        </x-admin.card>

        <x-admin.card title="Waiting for approval" icon="shield-check" :padding="false">
            <x-slot:actions><a href="{{ route('admin.approvals') }}" wire:navigate class="link text-sm">See all</a></x-slot:actions>
            <ul class="divide-y divide-line">
                @forelse ($queue as $driver)
                    <li>
                        <a href="{{ route('admin.approvals.review', $driver) }}" wire:navigate class="flex items-center gap-3 px-5 py-3 transition-colors hover:bg-slate-50">
                            <x-admin.avatar :name="$driver->displayName()" :photo="$driver->photo_path" />
                            <span class="min-w-0 flex-1">
                                <span class="block truncate font-medium">{{ $driver->displayName() }}</span>
                                <span class="block truncate text-sm text-ink-soft">{{ $driver->vehicle_type?->label() }}, {{ $driver->submitted_at?->diffForHumans() ?? 'not submitted' }}</span>
                            </span>
                            <x-icon name="chevron-right" class="size-4.5 text-slate-400" />
                        </a>
                    </li>
                @empty
                    <li><x-admin.empty icon="check-circle" title="No drivers waiting" text="New driver applications will appear here." /></li>
                @endforelse
            </ul>
        </x-admin.card>
    </div>
</div>
