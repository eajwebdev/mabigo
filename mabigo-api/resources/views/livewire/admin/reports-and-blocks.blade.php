<div>
    <x-admin.page-header title="Reports & Blocks" subtitle="No-show and complaint reports; block abusive phone numbers or devices." />

    <div class="grid items-start gap-5 lg:grid-cols-3">
        <x-admin.card title="Reports" icon="flag" class="lg:col-span-2" :padding="false">
            <x-slot:actions>
                <select wire:model.live="reportStatus" class="field w-40" aria-label="Report status">
                    <option value="open">Open</option><option value="resolved">Resolved</option><option value="dismissed">Dismissed</option><option value="all">All</option>
                </select>
            </x-slot:actions>
            <ul class="divide-y divide-line text-sm">
                @forelse ($reports as $rep)
                    <li class="px-5 py-4" wire:key="rep-{{ $rep->id }}">
                        <div class="flex flex-wrap items-center gap-x-3 gap-y-1">
                            <p class="font-semibold">{{ $rep->type->label() }}</p>
                            <x-admin.badge :status="$rep->status" />
                            <span class="text-ink-soft">by {{ $rep->reporter->value }}, {{ $rep->created_at->diffForHumans() }}</span>
                            <a href="{{ route('admin.rides.show', $rep->ride_id) }}" wire:navigate class="link sm:ml-auto">Ride {{ $rep->ride?->code }}</a>
                        </div>
                        <p class="mt-2">{{ $rep->details ?: 'No details' }}</p>
                        <p class="mt-1 text-ink-soft">Passenger: {{ $rep->ride?->guest?->name }} {{ \App\Support\PhoneNumber::display($rep->ride?->guest?->phone) }}. Driver: {{ $rep->ride?->driver?->displayName() ?? 'none' }}</p>
                        <div class="mt-3 flex flex-wrap gap-2">
                            @if ($rep->status->value === 'open')
                                <x-admin.button variant="success" icon="check" wire:click="setReportStatus({{ $rep->id }}, 'resolved')">Resolve</x-admin.button>
                                <x-admin.button variant="ghost" wire:click="setReportStatus({{ $rep->id }}, 'dismissed')">Dismiss</x-admin.button>
                            @endif
                            @if ($rep->reporter->value === 'driver' && $rep->ride?->guest)
                                <x-admin.button variant="ghost" icon="ban" wire:click="prefillBlock('phone', '{{ $rep->ride->guest->phone }}')" class="text-red-700">Block phone</x-admin.button>
                            @endif
                        </div>
                    </li>
                @empty
                    <li><x-admin.empty icon="flag" title="No reports" text="Reports from drivers and passengers will appear here." /></li>
                @endforelse
            </ul>
            @if ($reports->hasPages())<div class="border-t border-line px-5 py-3">{{ $reports->links() }}</div>@endif
        </x-admin.card>

        <div class="space-y-5">
            <x-admin.card title="Block a phone or device" icon="ban">
                <form wire:submit="block" class="space-y-4">
                    <x-admin.select label="What to block" name="blockType" wire:model="blockType"><option value="phone">Phone number</option><option value="device">Device ID</option></x-admin.select>
                    <x-admin.input label="Number or device ID" name="blockValue" wire:model="blockValue" placeholder="0917 123 4567" />
                    <x-admin.input label="Reason" name="blockReason" wire:model="blockReason" />
                    <x-admin.input label="Days" hint="Leave empty to block permanently." name="blockDays" type="number" min="1" wire:model="blockDays" />
                    <x-admin.button variant="danger" type="submit" class="w-full">Block</x-admin.button>
                </form>
            </x-admin.card>
            <x-admin.card title="Blocked" icon="lock" :padding="false">
                <ul class="divide-y divide-line text-sm">
                    @forelse ($blocks as $b)
                        <li class="flex items-center justify-between gap-2 px-5 py-2.5" wire:key="blk-{{ $b->id }}">
                            <div class="min-w-0"><p class="truncate font-medium">{{ $b->type->value === 'phone' ? \App\Support\PhoneNumber::display($b->value) : $b->value }}</p><p class="truncate text-xs text-ink-soft">{{ $b->reason }}, {{ $b->expires_at ? 'until '.$b->expires_at->format('M j, Y') : 'permanent' }}</p></div>
                            <button type="button" wire:click="unblock({{ $b->id }})" wire:confirm="Unblock?" class="link min-h-11 shrink-0 px-2">Unblock</button>
                        </li>
                    @empty
                        <li class="px-5 py-4 text-ink-soft">Nobody is blocked.</li>
                    @endforelse
                </ul>
            </x-admin.card>
        </div>
    </div>
</div>
