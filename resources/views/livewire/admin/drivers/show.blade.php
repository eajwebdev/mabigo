<div>
    <x-admin.page-header :title="$d->displayName()" :subtitle="($d->vehicle_type?->label() ?? '—').' · '.($d->vehicleNumber() ?? 'no plate').' · '.\App\Support\PhoneNumber::display($d->user?->phone)">
        <x-admin.badge :status="$d->status" class="text-sm" />
        @if (in_array($d->status->value, ['pending', 'resubmit']))
            <a href="{{ route('admin.approvals.review', $d) }}" wire:navigate class="rounded-lg bg-pink px-4 py-2 text-sm font-semibold text-white">Review documents</a>
        @endif
        @if ($d->status->value === 'approved')
            <x-admin.button variant="danger" wire:click="$set('suspendOpen', true)">Suspend</x-admin.button>
        @endif
        @if ($d->status->value === 'suspended')
            <x-admin.button variant="success" wire:click="reinstate" wire:confirm="Reinstate this driver?">Reinstate</x-admin.button>
        @endif
        @if ($d->is_online)
            <x-admin.button variant="ghost" wire:click="forceOffline" wire:confirm="Set this driver offline now?">Force offline</x-admin.button>
        @endif
    </x-admin.page-header>

    @error('action') <div class="mb-4 rounded-lg border border-red-200 bg-red-50 px-4 py-3 text-sm text-red-800">{{ $message }}</div> @enderror
    @if ($d->status_reason)<p class="mb-4 rounded-lg bg-slate-100 px-4 py-2 text-sm">Reason: {{ $d->status_reason }}</p>@endif
    @if ($expiringSoon)
        <p class="mb-4 rounded-lg border border-amber-200 bg-amber-50 px-4 py-2 text-sm font-medium text-amber-900">License {{ $d->license_expires_at->lt(today()) ? 'expired' : 'expires' }} on {{ $d->license_expires_at->format('M j, Y') }}.</p>
    @endif

    <div class="grid gap-6 lg:grid-cols-3">
        <x-admin.card title="Profile">
            <dl class="space-y-2 text-sm">
                @foreach ([
                    'License no.' => $d->license_no, 'License expiry' => $d->license_expires_at?->format('M j, Y'), 'Restrictions' => $d->license_restriction_codes,
                    'Birthdate' => $d->birthdate?->format('M j, Y'), 'Barangay' => $d->barangay?->name, 'Address' => $d->address,
                    'Emergency' => trim(($d->emergency_contact_name ?? '').' '.\App\Support\PhoneNumber::display($d->emergency_contact_phone)),
                    'Vehicle' => trim(($d->vehicle_make ?? '').' '.($d->vehicle_color ?? '')), 'LGU permit' => $d->lgu_permit_no,
                    'Approved' => $d->approved_at ? $d->approved_at->format('M j, Y').' by '.($d->approver?->name ?? '—') : null,
                    'Rating' => number_format($d->rating_avg, 2).' ('.$d->rating_count.')',
                    'Online' => $d->is_online ? 'Yes, last fix '.($d->location_at?->diffForHumans() ?? '—') : 'No',
                ] as $label => $value)
                    <div class="flex justify-between gap-3"><dt class="text-slate-brand">{{ $label }}</dt><dd class="text-right font-medium">{{ $value ?: '—' }}</dd></div>
                @endforeach
            </dl>
            <a href="{{ route('admin.history', ['driver' => $d->id, 'date' => today()->toDateString()]) }}" wire:navigate class="mt-4 inline-block text-sm font-medium text-pink hover:underline">Open driver history</a>
        </x-admin.card>

        <x-admin.card title="Documents" class="lg:col-span-2">
            <div class="grid grid-cols-2 gap-3 sm:grid-cols-4">
                @forelse ($documents as $doc)
                    <a href="{{ $doc->signedUrl(30) }}" target="_blank" rel="noopener" class="block rounded-xl border border-slate-200 p-2 hover:border-pink">
                        <img src="{{ $doc->signedUrl(30) }}" alt="{{ $doc->type->label() }}" class="h-24 w-full rounded-lg object-cover" loading="lazy">
                        <p class="mt-1 truncate text-xs font-medium">{{ $doc->type->label() }}</p>
                        <x-admin.badge :status="$doc->status" class="mt-1" />
                    </a>
                @empty
                    <p class="text-sm text-slate-brand">No documents uploaded.</p>
                @endforelse
            </div>
        </x-admin.card>

        <x-admin.card title="Status history" :padding="false">
            <ol class="divide-y divide-slate-100 text-sm">
                @forelse ($d->statusLogs as $log)
                    <li class="px-5 py-2.5"><p><span class="font-medium">{{ ucfirst($log->to_status) }}</span> <span class="text-slate-brand">· {{ $log->created_at?->format('M j, Y g:i A') }} · {{ $log->changer?->name ?? 'system/driver' }}</span></p>@if ($log->reason)<p class="text-slate-brand">{{ $log->reason }}</p>@endif</li>
                @empty
                    <li class="px-5 py-3 text-slate-brand">No history.</li>
                @endforelse
            </ol>
        </x-admin.card>

        <x-admin.card title="Recent rides" class="lg:col-span-2" :padding="false">
            <ul class="divide-y divide-slate-100 text-sm">
                @forelse ($rides as $ride)
                    <li><a href="{{ route('admin.rides.show', $ride) }}" wire:navigate class="flex justify-between px-5 py-2.5 hover:bg-slate-50"><span>{{ $ride->code }} · {{ $ride->guest?->name }}</span><span class="flex items-center gap-2"><x-admin.badge :status="$ride->status" /><span class="text-slate-brand">{{ $ride->created_at->format('M j') }}</span></span></a></li>
                @empty
                    <li class="px-5 py-3 text-slate-brand">No rides yet.</li>
                @endforelse
            </ul>
        </x-admin.card>

        <x-admin.card title="Ratings" :padding="false">
            <ul class="divide-y divide-slate-100 text-sm">
                @forelse ($ratings as $rating)
                    <li class="px-5 py-2.5"><span class="font-semibold text-amber-600">{{ str_repeat('★', $rating->score) }}</span> <span class="text-slate-brand">{{ $rating->comment }}</span></li>
                @empty
                    <li class="px-5 py-3 text-slate-brand">No ratings yet.</li>
                @endforelse
            </ul>
        </x-admin.card>

        <x-admin.card title="Reports" class="lg:col-span-2" :padding="false">
            <ul class="divide-y divide-slate-100 text-sm">
                @forelse ($reports as $report)
                    <li class="flex justify-between px-5 py-2.5"><span>{{ ucfirst(str_replace('_', ' ', $report->type->value)) }} by {{ $report->reporter->value }} · {{ $report->details }}</span><x-admin.badge :status="$report->status" /></li>
                @empty
                    <li class="px-5 py-3 text-slate-brand">No reports.</li>
                @endforelse
            </ul>
        </x-admin.card>
    </div>

    <x-admin.modal show="suspendOpen" title="Suspend driver">
        <p class="text-sm text-slate-brand">The driver goes offline immediately and gets an SMS with the reason.</p>
        <textarea wire:model="suspendReason" rows="3" class="mt-3 w-full rounded-lg border-slate-300 text-sm" placeholder="Reason (required)"></textarea>
        @error('suspendReason') <p class="text-sm text-red-600">{{ $message }}</p> @enderror
        <div class="mt-4 flex justify-end gap-2">
            <x-admin.button variant="ghost" wire:click="$set('suspendOpen', false)">Cancel</x-admin.button>
            <x-admin.button variant="danger" wire:click="suspend">Suspend</x-admin.button>
        </div>
    </x-admin.modal>
</div>
