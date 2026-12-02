<div>
    <x-admin.page-header title="Rides" subtitle="Every booking made in the passenger app." />

    <x-admin.card :padding="false">
        <div class="border-b border-line p-4">
            <div class="grid gap-3 sm:grid-cols-2 xl:grid-cols-4">
                <div class="relative">
                    <x-icon name="search" class="pointer-events-none absolute left-3.5 top-3 size-5 text-slate-400" />
                    <input type="search" wire:model.live.debounce.300ms="search" placeholder="Ride code, passenger or phone" class="field pl-11" aria-label="Search rides">
                </div>
                <input type="date" wire:model.live="date" class="field" aria-label="Date">
                <select wire:model.live="status" class="field" aria-label="Status">
                    <option value="">All statuses</option>
                    @foreach ($statuses as $s)<option value="{{ $s->value }}">{{ $s->label() }}</option>@endforeach
                </select>
                <select wire:model.live="barangay" class="field" aria-label="Drop-off barangay">
                    <option value="">All drop-off barangays</option>
                    @foreach ($barangays as $b)<option value="{{ $b->id }}">{{ $b->name }}</option>@endforeach
                </select>
            </div>
            <p class="mt-3 text-sm text-ink-soft" aria-live="polite"><span wire:loading.remove>{{ number_format($rides->total()) }} {{ \Illuminate\Support\Str::plural('ride', $rides->total()) }}</span><span wire:loading>Searching…</span></p>
        </div>
        <div class="overflow-x-auto transition-opacity" wire:loading.class="opacity-50">
            <table class="data-table stack">
                <thead><tr><th>Ride</th><th>Passenger</th><th>Driver</th><th>Drop-off</th><th class="text-right">Fare</th><th>Status</th></tr></thead>
                <tbody>
                    @forelse ($rides as $r)
                        <tr wire:key="ride-{{ $r->id }}">
                            <td class="lead"><a href="{{ route('admin.rides.show', $r) }}" wire:navigate class="group flex items-center gap-3"><span class="flex size-10 shrink-0 items-center justify-center rounded-xl bg-slate-100 text-navy-deep"><x-icon :name="$r->vehicle_type->value === 'pedicab' ? 'pedicab' : 'motorbike'" /></span><span><span class="block font-semibold group-hover:text-pink">{{ $r->code }}</span><span class="block text-xs text-ink-soft">{{ $r->created_at->format('M j, g:i A') }}, {{ $r->vehicle_type->label() }}</span></span></a></td>
                            <td data-label="Passenger"><span>{{ $r->guest?->name }}<span class="block text-xs text-ink-soft">{{ \App\Support\PhoneNumber::display($r->guest?->phone) }}</span></span></td>
                            <td data-label="Driver">{{ $r->driver?->displayName() ?? '—' }}</td>
                            <td data-label="Drop-off">{{ $r->dropoffBarangay?->name ?? $r->dropoff_details ?? '—' }}</td>
                            <td data-label="Fare" class="text-right font-medium tabular-nums">{{ $r->fare_estimate ? '₱'.number_format($r->fare_estimate, 2) : '—' }}</td>
                            <td data-label="Status"><x-admin.badge :status="$r->status" /></td>
                        </tr>
                    @empty
                        <tr><td colspan="6"><x-admin.empty icon="route" title="No rides match" text="Try a different date, status or ride code." class="w-full" /></td></tr>
                    @endforelse
                </tbody>
            </table>
        </div>
    </x-admin.card>
    <div class="mt-4">{{ $rides->links() }}</div>
</div>
