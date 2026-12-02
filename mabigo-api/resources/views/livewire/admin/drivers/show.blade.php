<div>
    <x-admin.page-header :title="$d->displayName()" :subtitle="($d->vehicle_type?->label() ?? '—').', '.($d->vehicleNumber() ?? 'no plate').', '.\App\Support\PhoneNumber::display($d->user?->phone)" :back="route('admin.drivers')" back-label="All drivers">
        <x-admin.badge :status="$d->status" class="text-sm" />
        @if (in_array($d->status->value, ['pending', 'resubmit']))
            <a href="{{ route('admin.approvals.review', $d) }}" wire:navigate class="btn btn-primary">Review documents</a>
        @endif
        @if ($d->is_online)
            <x-admin.button variant="ghost" wire:click="forceOffline" wire:confirm="Set this driver offline now?">Force offline</x-admin.button>
        @endif
        @if ($d->status->value === 'approved')
            <x-admin.button variant="danger" icon="ban" wire:click="$set('suspendOpen', true)">Suspend</x-admin.button>
        @endif
        @if ($d->status->value === 'suspended')
            <x-admin.button variant="success" icon="check" wire:click="reinstate" wire:confirm="Reinstate this driver?">Reinstate</x-admin.button>
        @endif
    </x-admin.page-header>

    @error('action') <x-admin.alert tone="error">{{ $message }}</x-admin.alert> @enderror
    @if ($d->status_reason)<x-admin.alert>Reason: {{ $d->status_reason }}</x-admin.alert>@endif
    @if ($expiringSoon)
        <x-admin.alert tone="warning"><span class="font-medium">License {{ $d->license_expires_at->lt(today()) ? 'expired' : 'expires' }} on {{ $d->license_expires_at->format('M j, Y') }}.</span></x-admin.alert>
    @endif

    <div class="grid gap-5 lg:grid-cols-3">
        <x-admin.card title="Profile" icon="user" class="lg:row-span-2">
            <div class="mb-5 flex items-center gap-4">
                <x-admin.avatar :name="$d->displayName()" :photo="$d->photo_path" :online="$d->is_online" class="size-16" />
                <div>
                    <p class="font-semibold">{{ $d->full_name }}</p>
                    <p class="text-sm text-ink-soft">{{ $d->is_online ? 'Online, last position '.($d->location_at?->diffForHumans() ?? 'unknown') : 'Offline' }}</p>
                    <p class="mt-1 flex items-center gap-2 text-sm"><x-admin.stars :score="(int) round($d->rating_avg)" /> {{ $d->rating_count ? number_format($d->rating_avg, 2)." (".$d->rating_count.")" : "No ratings yet" }}</p>
                </div>
            </div>
            <x-admin.facts :items="[
                'Google account' => $d->user?->google_email,
                'License no.' => $d->license_no,
                'License expiry' => $d->license_expires_at?->format('M j, Y'),
                'Restrictions' => $d->license_restriction_codes,
                'Birthdate' => $d->birthdate?->format('M j, Y'),
                'Barangay' => $d->barangay?->name,
                'Address' => $d->address,
                'Emergency' => trim(($d->emergency_contact_name ?? '').' '.\App\Support\PhoneNumber::display($d->emergency_contact_phone)),
                'Vehicle' => trim(($d->vehicle_make ?? '').' '.($d->vehicle_color ?? '')),
                'LGU permit' => $d->lgu_permit_no,
                'Approved' => $d->approved_at ? $d->approved_at->format('M j, Y').' by '.($d->approver?->name ?? '—') : null,
            ]" />
            <a href="{{ route('admin.history', ['driver' => $d->id, 'date' => today()->toDateString()]) }}" wire:navigate class="btn btn-ghost mt-5 w-full"><x-icon name="history" class="size-4.5" />Open driver history</a>
        </x-admin.card>

        <x-admin.card title="Documents" icon="id-card" class="lg:col-span-2">
            <div class="grid grid-cols-2 gap-3 sm:grid-cols-4">
                @forelse ($documents as $doc)
                    <a href="{{ $doc->signedUrl(30) }}" target="_blank" rel="noopener" class="block rounded-xl border border-line p-2 transition-colors hover:border-pink">
                        <img src="{{ $doc->signedUrl(30) }}" alt="{{ $doc->type->label() }}" class="h-24 w-full rounded-lg bg-slate-100 object-cover" loading="lazy">
                        <p class="mt-2 truncate text-sm font-medium">{{ $doc->type->label() }}</p>
                        <x-admin.badge :status="$doc->status" class="mt-1" />
                    </a>
                @empty
                    <p class="col-span-full text-sm text-ink-soft">No documents uploaded.</p>
                @endforelse
            </div>
        </x-admin.card>

        <x-admin.card title="Recent rides" icon="route" class="lg:col-span-2" :padding="false">
            <ul class="divide-y divide-line text-sm">
                @forelse ($rides as $ride)
                    <li><a href="{{ route('admin.rides.show', $ride) }}" wire:navigate class="flex items-center justify-between gap-3 px-5 py-2.5 transition-colors hover:bg-slate-50"><span class="min-w-0"><span class="font-semibold">{{ $ride->code }}</span> <span class="text-ink-soft">{{ $ride->guest?->name }}</span></span><span class="flex shrink-0 items-center gap-3"><x-admin.badge :status="$ride->status" /><span class="w-12 text-right text-ink-soft">{{ $ride->created_at->format('M j') }}</span></span></a></li>
                @empty
                    <li><x-admin.empty icon="route" title="No rides yet" /></li>
                @endforelse
            </ul>
        </x-admin.card>

        <x-admin.card title="Status history" icon="history" :padding="false">
            <ol class="divide-y divide-line text-sm">
                @forelse ($d->statusLogs as $log)
                    <li class="px-5 py-2.5"><p class="font-medium">{{ ucfirst($log->to_status) }}</p><p class="text-xs text-ink-soft">{{ $log->created_at?->format('M j, Y g:i A') }}, {{ $log->changer?->name ?? 'system or driver' }}</p>@if ($log->reason)<p class="mt-0.5 text-ink-soft">{{ $log->reason }}</p>@endif</li>
                @empty
                    <li class="px-5 py-4 text-ink-soft">No history.</li>
                @endforelse
            </ol>
        </x-admin.card>

        <x-admin.card title="Ratings" icon="star" :padding="false">
            <ul class="divide-y divide-line text-sm">
                @forelse ($ratings as $rating)
                    <li class="flex items-center gap-3 px-5 py-2.5"><x-admin.stars :score="$rating->score" /> <span class="text-ink-soft">{{ $rating->comment }}</span></li>
                @empty
                    <li class="px-5 py-4 text-ink-soft">No ratings yet.</li>
                @endforelse
            </ul>
        </x-admin.card>

        <x-admin.card title="Reports" icon="flag" :padding="false">
            <ul class="divide-y divide-line text-sm">
                @forelse ($reports as $report)
                    <li class="flex items-center justify-between gap-3 px-5 py-2.5"><span>{{ ucfirst(str_replace('_', ' ', $report->type->value)) }} by {{ $report->reporter->value }}<span class="block text-ink-soft">{{ $report->details }}</span></span><x-admin.badge :status="$report->status" /></li>
                @empty
                    <li class="px-5 py-4 text-ink-soft">No reports.</li>
                @endforelse
            </ul>
        </x-admin.card>
    </div>

    <x-admin.modal show="suspendOpen" title="Suspend driver">
        <p class="text-sm text-ink-soft">The driver goes offline immediately and gets an SMS with the reason.</p>
        <label for="suspend-reason" class="mt-4 block text-sm font-medium">Reason (required)</label>
        <textarea id="suspend-reason" wire:model="suspendReason" rows="3" class="field mt-1.5"></textarea>
        @error('suspendReason') <p class="mt-1.5 text-sm text-red-700" role="alert">{{ $message }}</p> @enderror
        <div class="mt-5 flex justify-end gap-2">
            <x-admin.button variant="ghost" wire:click="$set('suspendOpen', false)">Cancel</x-admin.button>
            <x-admin.button variant="danger" wire:click="suspend" wire:loading.attr="disabled">Suspend driver</x-admin.button>
        </div>
    </x-admin.modal>
</div>
