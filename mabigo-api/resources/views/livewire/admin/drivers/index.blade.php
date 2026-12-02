<div>
    <x-admin.page-header title="Drivers" subtitle="Search by name, plate, license number, phone or barangay." />

    <x-admin.card :padding="false">
        {{-- Status tabs: the most common filter is one tap away, with live counts. --}}
        <nav class="flex gap-1 overflow-x-auto border-b border-line px-3 pt-2" aria-label="Filter by status">
            @php $tabs = ['' => ['All', $counts->sum()]] + collect($statuses)->filter(fn ($s) => in_array($s->value, ['pending', 'resubmit', 'approved'], true) || ($counts[$s->value] ?? 0) > 0)
                ->mapWithKeys(fn ($s) => [$s->value => [$s->label(), $counts[$s->value] ?? 0]])->all(); @endphp
            @foreach ($tabs as $value => [$label, $count])
                <button type="button" wire:click="$set('status', '{{ $value }}')" @class([
                    'flex min-h-11 shrink-0 items-center gap-2 border-b-2 px-3 text-sm font-medium whitespace-nowrap transition-colors',
                    'border-pink text-navy' => $status === $value,
                    'border-transparent text-ink-soft hover:text-navy' => $status !== $value,
                ]) aria-pressed="{{ $status === $value ? 'true' : 'false' }}">{{ $label }}
                    <span @class(['rounded-full px-1.5 text-xs tabular-nums', 'bg-pink text-white' => $status === $value, 'bg-slate-100' => $status !== $value])>{{ $count }}</span>
                </button>
            @endforeach
        </nav>
        <div class="border-b border-line p-4">
            <div class="grid gap-3 sm:grid-cols-2 xl:grid-cols-4">
                <div class="relative sm:col-span-2">
                    <x-icon name="search" class="pointer-events-none absolute left-3.5 top-3 size-5 text-slate-400" />
                    <input type="search" wire:model.live.debounce.300ms="search" placeholder="Name, plate, license, phone or barangay" class="field pl-11" aria-label="Search drivers">
                </div>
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
                <div class="flex items-center gap-3">
                    @if ($search !== '' || $status !== '' || $online !== '' || $barangay !== '' || $expiring)
                        <button type="button" wire:click="clearFilters" class="link text-sm">Clear filters</button>
                    @endif
                    <p class="text-sm text-ink-soft" aria-live="polite"><span wire:loading.remove>{{ $drivers->total() }} {{ \Illuminate\Support\Str::plural('driver', $drivers->total()) }}</span><span wire:loading>Searching…</span></p>
                </div>
            </div>
        </div>
        <div class="overflow-x-auto transition-opacity" wire:loading.class="opacity-50">
            <table class="data-table stack">
                <thead><tr><th>Driver</th><th>Vehicle</th><th>License</th><th>Barangay</th><th>Status</th><th>Online</th></tr></thead>
                <tbody>
                    @forelse ($drivers as $d)
                        @php $soon = $d->license_expires_at && $d->license_expires_at->lte(today()->addDays(30)); @endphp
                        <tr wire:key="drv-{{ $d->id }}">
                            <td class="lead"><a href="{{ route('admin.drivers.show', $d) }}" wire:navigate class="group flex items-center gap-3"><x-admin.avatar :name="$d->displayName()" :photo="$d->photo_path" :online="$d->is_online" /><span class="min-w-0"><span class="block font-semibold group-hover:text-pink">{{ $d->displayName() }}</span><span class="block text-xs text-ink-soft">{{ \App\Support\PhoneNumber::display($d->user?->phone) }}</span>
                                <span class="mt-1.5 flex flex-wrap items-center gap-x-2 gap-y-1 text-xs text-ink-soft md:hidden"><x-admin.badge :status="$d->status" /><span>{{ $d->vehicle_type?->label() }} {{ $d->vehicleNumber() }}</span>@if ($d->barangay)<span>· {{ $d->barangay->name }}</span>@endif @if ($soon)<span class="font-semibold text-amber-800">· license exp. {{ $d->license_expires_at->format('M j') }}</span>@endif</span></span></a></td>
                            <td data-label="Vehicle" class="max-md:hidden"><span>{{ $d->vehicle_type?->label() }}<span class="block text-xs font-medium text-ink-soft">{{ $d->vehicleNumber() }}</span></span></td>
                            <td data-label="License" class="max-md:hidden"><span>{{ $d->license_no ?? '—' }}@if ($d->license_expires_at)<span class="mt-0.5 flex items-center gap-1 text-xs {{ $soon ? 'font-semibold text-amber-800' : 'text-ink-soft' }}">@if ($soon)<x-icon name="alert" class="size-3.5" />@endif exp. {{ $d->license_expires_at->format('M j, Y') }}</span>@endif</span></td>
                            <td data-label="Barangay" class="max-md:hidden">{{ $d->barangay?->name ?? '—' }}</td>
                            <td data-label="Status" class="max-md:hidden"><x-admin.badge :status="$d->status" /></td>
                            <td data-label="Online" class="max-md:hidden">@if ($d->is_online)<span class="inline-flex items-center gap-1.5 font-medium text-green-800"><span class="size-2 rounded-full bg-success"></span>Online</span>@else<span class="text-ink-soft">Offline</span>@endif</td>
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
