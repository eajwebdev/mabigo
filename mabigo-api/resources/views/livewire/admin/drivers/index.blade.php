<div>
    <x-admin.page-header title="Drivers" subtitle="Search by name, plate, license number, phone or barangay." />

    <x-admin.card :padding="false">
        <div class="border-b border-line p-4">
            <div class="grid gap-3 sm:grid-cols-2 xl:grid-cols-5">
                <div class="relative sm:col-span-2">
                    <x-icon name="search" class="pointer-events-none absolute left-3.5 top-3 size-5 text-slate-400" />
                    <input type="search" wire:model.live.debounce.300ms="search" placeholder="Search drivers" class="field pl-11" aria-label="Search drivers">
                </div>
                <select wire:model.live="status" class="field" aria-label="Status">
                    <option value="">All statuses</option>
                    @foreach ($statuses as $s)<option value="{{ $s->value }}">{{ $s->label() }}</option>@endforeach
                </select>
                <select wire:model.live="online" class="field" aria-label="Online">
                    <option value="">Online and offline</option><option value="1">Online now</option><option value="0">Offline</option>
                </select>
                <select wire:model.live="barangay" class="field" aria-label="Barangay">
                    <option value="">All barangays</option>
                    @foreach ($barangays as $b)<option value="{{ $b->id }}">{{ $b->name }}</option>@endforeach
                </select>
            </div>
            <div class="mt-2 flex flex-wrap items-center justify-between gap-2">
                <label class="inline-flex min-h-11 items-center gap-3 text-sm"><input type="checkbox" wire:model.live="expiring" class="check"> License expired or expiring within 30 days</label>
                <p class="text-sm text-ink-soft" aria-live="polite"><span wire:loading.remove>{{ $drivers->total() }} {{ \Illuminate\Support\Str::plural('driver', $drivers->total()) }}</span><span wire:loading>Searching…</span></p>
            </div>
        </div>
        <div class="overflow-x-auto transition-opacity" wire:loading.class="opacity-50">
            <table class="data-table stack">
                <thead><tr><th>Driver</th><th>Vehicle</th><th>License</th><th>Barangay</th><th>Status</th><th>Online</th></tr></thead>
                <tbody>
                    @forelse ($drivers as $d)
                        @php $soon = $d->license_expires_at && $d->license_expires_at->lte(today()->addDays(30)); @endphp
                        <tr wire:key="drv-{{ $d->id }}">
                            <td class="lead"><a href="{{ route('admin.drivers.show', $d) }}" wire:navigate class="group flex items-center gap-3"><x-admin.avatar :name="$d->displayName()" :photo="$d->photo_path" :online="$d->is_online" /><span><span class="block font-semibold group-hover:text-pink">{{ $d->displayName() }}</span><span class="block text-xs text-ink-soft">{{ \App\Support\PhoneNumber::display($d->user?->phone) }}</span></span></a></td>
                            <td data-label="Vehicle"><span>{{ $d->vehicle_type?->label() }}<span class="block text-xs font-medium text-ink-soft">{{ $d->vehicleNumber() }}</span></span></td>
                            <td data-label="License"><span>{{ $d->license_no ?? '—' }}@if ($d->license_expires_at)<span class="mt-0.5 flex items-center gap-1 text-xs {{ $soon ? 'font-semibold text-amber-800' : 'text-ink-soft' }}">@if ($soon)<x-icon name="alert" class="size-3.5" />@endif exp. {{ $d->license_expires_at->format('M j, Y') }}</span>@endif</span></td>
                            <td data-label="Barangay">{{ $d->barangay?->name ?? '—' }}</td>
                            <td data-label="Status"><x-admin.badge :status="$d->status" /></td>
                            <td data-label="Online">@if ($d->is_online)<span class="inline-flex items-center gap-1.5 font-medium text-green-800"><span class="size-2 rounded-full bg-success"></span>Online</span>@else<span class="text-ink-soft">Offline</span>@endif</td>
                        </tr>
                    @empty
                        <tr><td colspan="6"><x-admin.empty icon="users" title="No drivers match" text="Try a different name, plate or filter." class="w-full" /></td></tr>
                    @endforelse
                </tbody>
            </table>
        </div>
    </x-admin.card>
    <div class="mt-4">{{ $drivers->links() }}</div>
</div>
