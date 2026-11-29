<div>
    <x-admin.page-header title="Rides" />
    <div class="mb-4 grid gap-3 sm:grid-cols-2 lg:grid-cols-4">
        <input type="search" wire:model.live.debounce.300ms="search" placeholder="Ride code, passenger name or phone" class="rounded-lg border-slate-300 text-sm" aria-label="Search rides">
        <input type="date" wire:model.live="date" class="rounded-lg border-slate-300 text-sm" aria-label="Date">
        <select wire:model.live="status" class="rounded-lg border-slate-300 text-sm" aria-label="Status">
            <option value="">All statuses</option>
            @foreach ($statuses as $s)<option value="{{ $s->value }}">{{ $s->label() }}</option>@endforeach
        </select>
        <select wire:model.live="barangay" class="rounded-lg border-slate-300 text-sm" aria-label="Drop-off barangay">
            <option value="">All drop-off barangays</option>
            @foreach ($barangays as $b)<option value="{{ $b->id }}">{{ $b->name }}</option>@endforeach
        </select>
    </div>
    <x-admin.card :padding="false">
        <div class="overflow-x-auto">
            <table class="min-w-full text-sm">
                <thead class="bg-slate-50 text-left text-xs uppercase tracking-wide text-slate-brand">
                    <tr><th class="px-4 py-3">Ride</th><th class="px-4 py-3">Passenger</th><th class="px-4 py-3">Driver</th><th class="px-4 py-3">Drop-off</th><th class="px-4 py-3">Fare</th><th class="px-4 py-3">Status</th></tr>
                </thead>
                <tbody class="divide-y divide-slate-100">
                    @forelse ($rides as $r)
                        <tr class="hover:bg-slate-50">
                            <td class="px-4 py-3"><a href="{{ route('admin.rides.show', $r) }}" wire:navigate class="font-semibold hover:text-pink">{{ $r->code }}</a><p class="text-xs text-slate-brand">{{ $r->created_at->format('M j, g:i A') }} · {{ $r->vehicle_type->label() }}</p></td>
                            <td class="px-4 py-3">{{ $r->guest?->name }}<p class="text-xs text-slate-brand">{{ \App\Support\PhoneNumber::display($r->guest?->phone) }}</p></td>
                            <td class="px-4 py-3">{{ $r->driver?->displayName() ?? '—' }}</td>
                            <td class="px-4 py-3">{{ $r->dropoffBarangay?->name ?? $r->dropoff_details ?? '—' }}</td>
                            <td class="px-4 py-3">{{ $r->fare_estimate ? '₱'.number_format($r->fare_estimate, 2) : '—' }}</td>
                            <td class="px-4 py-3"><x-admin.badge :status="$r->status" /></td>
                        </tr>
                    @empty
                        <tr><td colspan="6" class="px-4 py-10 text-center text-slate-brand">No rides match.</td></tr>
                    @endforelse
                </tbody>
            </table>
        </div>
    </x-admin.card>
    <div class="mt-4">{{ $rides->links() }}</div>
</div>
