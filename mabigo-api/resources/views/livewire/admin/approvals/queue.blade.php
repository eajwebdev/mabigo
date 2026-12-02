<div wire:poll.20s>
    <x-admin.page-header title="Driver Approvals" subtitle="Oldest first. Check every photo against the typed details before approving." />

    <x-admin.card :title="'Waiting for approval ('.$pending->count().')'" icon="shield-check" :padding="false">
        <ul class="divide-y divide-line">
            @forelse ($pending as $driver)
                <li>
                    <a href="{{ route('admin.approvals.review', $driver) }}" wire:navigate class="flex flex-col gap-3 px-5 py-4 transition-colors hover:bg-slate-50 sm:flex-row sm:items-center" data-pending-driver="{{ $driver->id }}">
                        <span class="flex min-w-0 flex-1 items-center gap-3">
                            <x-admin.avatar :name="$driver->displayName()" :photo="$driver->photo_path" class="size-12" />
                            <span class="min-w-0">
                                <span class="block truncate font-semibold">{{ $driver->displayName() }}</span>
                                <span class="block text-sm text-ink-soft">{{ $driver->vehicle_type?->label() }}, {{ $driver->vehicleNumber() ?? 'no plate' }}, {{ $driver->barangay?->name ?? 'no barangay' }}</span>
                            </span>
                        </span>
                        <span class="flex flex-wrap items-center gap-x-5 gap-y-2 text-sm text-ink-soft">
                            <span class="inline-flex items-center gap-1.5"><x-icon name="camera" class="size-4" />{{ $driver->documents_count }} photos</span>
                            <span class="inline-flex items-center gap-1.5"><x-icon name="clock" class="size-4" />{{ $driver->submitted_at?->diffForHumans() ?? '—' }}</span>
                            <span class="btn btn-primary ml-auto">Review</span>
                        </span>
                    </a>
                </li>
            @empty
                <li><x-admin.empty icon="check-circle" title="No drivers waiting. Salamat!" text="New applications appear here as soon as a driver submits them." /></li>
            @endforelse
        </ul>
    </x-admin.card>

    @if ($resubmit->isNotEmpty())
        <x-admin.card title="Asked to resubmit" icon="rotate" class="mt-5" :padding="false">
            <ul class="divide-y divide-line text-sm">
                @foreach ($resubmit as $driver)
                    <li>
                        <a href="{{ route('admin.drivers.show', $driver) }}" wire:navigate class="flex items-center gap-3 px-5 py-3 transition-colors hover:bg-slate-50">
                            <x-admin.avatar :name="$driver->displayName()" :photo="$driver->photo_path" />
                            <span class="min-w-0 flex-1">
                                <span class="block font-semibold">{{ $driver->displayName() }}</span>
                                <span class="block text-ink-soft">{{ $driver->status_reason }}</span>
                            </span>
                            <span class="hidden shrink-0 text-xs text-ink-soft sm:block">Waiting for the driver</span>
                            <x-icon name="chevron-right" class="size-4.5 shrink-0 text-slate-400" />
                        </a>
                    </li>
                @endforeach
            </ul>
        </x-admin.card>
    @endif
</div>
