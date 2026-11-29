<div wire:poll.20s>
    <x-admin.page-header title="Driver Approvals" subtitle="Oldest first. Check every photo against the typed details before approving." />

    <x-admin.card :title="'Waiting for approval ('.$pending->count().')'" :padding="false">
        <ul class="divide-y divide-slate-100">
            @forelse ($pending as $driver)
                <li>
                    <a href="{{ route('admin.approvals.review', $driver) }}" wire:navigate class="flex flex-col gap-2 px-5 py-4 hover:bg-slate-50 sm:flex-row sm:items-center sm:justify-between" data-pending-driver="{{ $driver->id }}">
                        <div class="min-w-0">
                            <p class="font-semibold">{{ $driver->displayName() }}</p>
                            <p class="text-sm text-slate-brand">
                                {{ $driver->vehicle_type?->label() }} · {{ $driver->vehicleNumber() ?? 'no plate' }} · {{ $driver->barangay?->name ?? 'no barangay' }}
                            </p>
                        </div>
                        <div class="flex items-center gap-3 text-sm">
                            <span class="text-slate-brand">{{ $driver->documents_count }} photos</span>
                            <span class="text-slate-brand">submitted {{ $driver->submitted_at?->diffForHumans() ?? '—' }}</span>
                            <span class="rounded-lg bg-pink px-3 py-1.5 font-semibold text-white">Review</span>
                        </div>
                    </a>
                </li>
            @empty
                <li class="px-5 py-10 text-center text-slate-brand">No drivers waiting. Salamat!</li>
            @endforelse
        </ul>
    </x-admin.card>

    @if ($resubmit->isNotEmpty())
        <x-admin.card title="Asked to resubmit" class="mt-6" :padding="false">
            <ul class="divide-y divide-slate-100 text-sm">
                @foreach ($resubmit as $driver)
                    <li class="flex items-center justify-between gap-3 px-5 py-3">
                        <a href="{{ route('admin.drivers.show', $driver) }}" wire:navigate class="font-medium hover:text-pink">{{ $driver->displayName() }}</a>
                        <span class="truncate text-slate-brand">{{ $driver->status_reason }}</span>
                    </li>
                @endforeach
            </ul>
        </x-admin.card>
    @endif
</div>
