<div>
    <x-admin.page-header title="Drivers" subtitle="Search by name, plate, license number, phone or barangay." />

    <div class="mb-4 grid gap-3 sm:grid-cols-2 lg:grid-cols-5">
        <input type="search" wire:model.live.debounce.300ms="search" placeholder="Search…" class="rounded-lg border-slate-300 text-sm focus:border-pink focus:ring-pink lg:col-span-2" aria-label="Search drivers">
        <select wire:model.live="status" class="rounded-lg border-slate-300 text-sm" aria-label="Status">
            <option value="">All statuses</option>
            @foreach ($statuses as $s)<option value="{{ $s->value }}">{{ $s->label() }}</option>@endforeach
        </select>
        <select wire:model.live="online" class="rounded-lg border-slate-300 text-sm" aria-label="Online">
            <option value="">Online + offline</option><option value="1">Online now</option><option value="0">Offline</option>
        </select>
        <select wire:model.live="barangay" class="rounded-lg border-slate-300 text-sm" aria-label="Barangay">
            <option value="">All barangays</option>
            @foreach ($barangays as $b)<option value="{{ $b->id }}">{{ $b->name }}</option>@endforeach
        </select>
    </div>
    <label class="mb-4 inline-flex items-center gap-2 text-sm"><input type="checkbox" wire:model.live="expiring" class="rounded border-slate-300 text-pink focus:ring-pink"> License expired or expiring within 30 days</label>

    <x-admin.card :padding="false">
        <div class="overflow-x-auto">
            <table class="min-w-full text-sm">
                <thead class="bg-slate-50 text-left text-xs uppercase tracking-wide text-slate-brand">
                    <tr><th class="px-4 py-3">Driver</th><th class="px-4 py-3">Vehicle</th><th class="px-4 py-3">License</th><th class="px-4 py-3">Barangay</th><th class="px-4 py-3">Status</th><th class="px-4 py-3">Online</th></tr>
                </thead>
                <tbody class="divide-y divide-slate-100">
                    @forelse ($drivers as $d)
                        @php $soon = $d->license_expires_at && $d->license_expires_at->lte(today()->addDays(30)); @endphp
                        <tr class="hover:bg-slate-50">
                            <td class="px-4 py-3"><a href="{{ route('admin.drivers.show', $d) }}" wire:navigate class="font-semibold hover:text-pink">{{ $d->displayName() }}</a><p class="text-xs text-slate-brand">{{ \App\Support\PhoneNumber::display($d->user?->phone) }}</p></td>
                            <td class="px-4 py-3">{{ $d->vehicle_type?->label() }}<p class="text-xs text-slate-brand">{{ $d->vehicleNumber() }}</p></td>
                            <td class="px-4 py-3 {{ $soon ? 'bg-amber-50' : '' }}">{{ $d->license_no ?? '—' }}<p class="text-xs {{ $soon ? 'font-semibold text-amber-700' : 'text-slate-brand' }}">{{ $d->license_expires_at ? 'exp. '.$d->license_expires_at->format('M j, Y') : '' }}</p></td>
                            <td class="px-4 py-3">{{ $d->barangay?->name ?? '—' }}</td>
                            <td class="px-4 py-3"><x-admin.badge :status="$d->status" /></td>
                            <td class="px-4 py-3">@if ($d->is_online)<span class="inline-flex items-center gap-1.5 text-green-700"><span class="size-2 rounded-full bg-success"></span>Online</span>@else<span class="text-slate-brand">Offline</span>@endif</td>
                        </tr>
                    @empty
                        <tr><td colspan="6" class="px-4 py-10 text-center text-slate-brand">No drivers match.</td></tr>
                    @endforelse
                </tbody>
            </table>
        </div>
    </x-admin.card>
    <div class="mt-4">{{ $drivers->links() }}</div>
</div>
