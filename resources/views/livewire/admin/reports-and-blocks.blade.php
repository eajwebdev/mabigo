<div>
    <x-admin.page-header title="Reports & Blocks" subtitle="No-show and complaint reports; block abusive phone numbers or devices." />

    <div class="grid gap-6 lg:grid-cols-3">
        <x-admin.card title="Reports" class="lg:col-span-2" :padding="false">
            <x-slot:actions>
                <select wire:model.live="reportStatus" class="rounded-lg border-slate-300 py-1.5 text-sm" aria-label="Report status">
                    <option value="open">Open</option><option value="resolved">Resolved</option><option value="dismissed">Dismissed</option><option value="all">All</option>
                </select>
            </x-slot:actions>
            <ul class="divide-y divide-slate-100 text-sm">
                @forelse ($reports as $rep)
                    <li class="flex flex-col gap-2 px-5 py-3 sm:flex-row sm:items-center sm:justify-between" wire:key="rep-{{ $rep->id }}">
                        <div class="min-w-0">
                            <p class="font-medium">{{ $rep->type->label() }} <span class="text-slate-brand">by {{ $rep->reporter->value }} · ride <a href="{{ route('admin.rides.show', $rep->ride_id) }}" wire:navigate class="text-pink">{{ $rep->ride?->code }}</a> · {{ $rep->created_at->diffForHumans() }}</span></p>
                            <p class="text-slate-brand">{{ $rep->details ?: 'No details' }}</p>
                            <p class="text-xs text-slate-brand">Passenger: {{ $rep->ride?->guest?->name }} {{ \App\Support\PhoneNumber::display($rep->ride?->guest?->phone) }} · Driver: {{ $rep->ride?->driver?->displayName() }}</p>
                        </div>
                        <div class="flex shrink-0 flex-wrap items-center gap-2">
                            <x-admin.badge :status="$rep->status" />
                            @if ($rep->status->value === 'open')
                                <x-admin.button variant="success" wire:click="setReportStatus({{ $rep->id }}, 'resolved')">Resolve</x-admin.button>
                                <x-admin.button variant="ghost" wire:click="setReportStatus({{ $rep->id }}, 'dismissed')">Dismiss</x-admin.button>
                            @endif
                            @if ($rep->reporter->value === 'driver' && $rep->ride?->guest)
                                <x-admin.button variant="ghost" wire:click="prefillBlock('phone', '{{ $rep->ride->guest->phone }}')">Block phone…</x-admin.button>
                            @endif
                        </div>
                    </li>
                @empty
                    <li class="px-5 py-10 text-center text-slate-brand">No reports.</li>
                @endforelse
            </ul>
            <div class="px-5 py-3">{{ $reports->links() }}</div>
        </x-admin.card>

        <div class="space-y-6">
            <x-admin.card title="Block a phone or device">
                <form wire:submit="block" class="space-y-3">
                    <select wire:model="blockType" class="w-full rounded-lg border-slate-300 text-sm" aria-label="Block type"><option value="phone">Phone number</option><option value="device">Device ID</option></select>
                    <x-admin.input label="Value" name="blockValue" wire:model="blockValue" placeholder="0917 123 4567 or device UUID" />
                    <x-admin.input label="Reason" name="blockReason" wire:model="blockReason" />
                    <x-admin.input label="Days (empty = permanent)" name="blockDays" type="number" min="1" wire:model="blockDays" />
                    <x-admin.button variant="danger" type="submit" class="w-full">Block</x-admin.button>
                </form>
            </x-admin.card>
            <x-admin.card title="Blocked" :padding="false">
                <ul class="divide-y divide-slate-100 text-sm">
                    @forelse ($blocks as $b)
                        <li class="flex items-center justify-between gap-2 px-5 py-2.5" wire:key="blk-{{ $b->id }}">
                            <div class="min-w-0"><p class="truncate font-medium">{{ $b->type->value === 'phone' ? \App\Support\PhoneNumber::display($b->value) : $b->value }}</p><p class="truncate text-xs text-slate-brand">{{ $b->reason }} · {{ $b->expires_at ? 'until '.$b->expires_at->format('M j, Y') : 'permanent' }}</p></div>
                            <button wire:click="unblock({{ $b->id }})" wire:confirm="Unblock?" class="shrink-0 text-sm font-medium text-pink hover:underline">Unblock</button>
                        </li>
                    @empty
                        <li class="px-5 py-3 text-slate-brand">Nobody is blocked.</li>
                    @endforelse
                </ul>
            </x-admin.card>
        </div>
    </div>
</div>
