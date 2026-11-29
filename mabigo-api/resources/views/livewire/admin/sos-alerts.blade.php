<div wire:poll.15s>
    <x-admin.page-header title="SOS Alerts" subtitle="New alerts ring on every admin page. Call the passenger/driver and the LGU hotline, then mark handled.">
        <button type="button" data-enable-alerts class="rounded-lg bg-navy px-4 py-2 text-sm font-semibold text-white">Enable sound &amp; notifications</button>
    </x-admin.page-header>

    <x-admin.card :title="'Open ('.$open->count().')'" :padding="false">
        <ul class="divide-y divide-slate-100">
            @forelse ($open as $a)
                @php $who = $a->raised_by->value === 'driver' ? $a->driver?->displayName() : $a->guest?->name; $phone = $a->raised_by->value === 'driver' ? $a->driver?->user?->phone : $a->guest?->phone; $sosMap = json_encode(['markers' => [['lat' => $a->location->lat, 'lng' => $a->location->lng, 'color' => '#DC2626', 'title' => 'SOS']], 'zoom' => 16]); @endphp
                <li class="grid gap-4 p-5 md:grid-cols-3" wire:key="sos-{{ $a->id }}">
                    <div class="md:col-span-1">
                        <p class="font-semibold text-red-700">SOS from {{ $a->raised_by->value }}: {{ $who }}</p>
                        <p class="text-sm"><a href="tel:{{ $phone }}" class="font-medium text-pink">{{ \App\Support\PhoneNumber::display($phone) }}</a></p>
                        <p class="text-sm text-slate-brand">{{ $a->created_at->format('M j, g:i:s A') }} ({{ $a->created_at->diffForHumans() }})</p>
                        @if ($a->ride)<a href="{{ route('admin.rides.show', $a->ride) }}" wire:navigate class="text-sm font-medium text-pink hover:underline">Ride {{ $a->ride->code }}</a>@endif
                        <x-admin.button variant="danger" class="mt-3" wire:click="startHandling({{ $a->id }})">Mark handled</x-admin.button>
                    </div>
                    <div class="md:col-span-2" wire:ignore>
                        <div data-static-map data-json="{{ $sosMap }}" class="h-56 w-full overflow-hidden rounded-xl border border-slate-200"></div>
                    </div>
                </li>
            @empty
                <li class="px-5 py-10 text-center text-slate-brand">No open SOS alerts.</li>
            @endforelse
        </ul>
    </x-admin.card>

    <x-admin.card title="Recently handled" class="mt-6" :padding="false">
        <ul class="divide-y divide-slate-100 text-sm">
            @forelse ($handled as $a)
                <li class="px-5 py-2.5"><span class="font-medium">{{ $a->created_at->format('M j, g:i A') }}</span> · {{ $a->raised_by->value }} · handled by {{ $a->handler?->name }}: <span class="text-slate-brand">{{ $a->handled_note }}</span></li>
            @empty
                <li class="px-5 py-3 text-slate-brand">None yet.</li>
            @endforelse
        </ul>
    </x-admin.card>

    <x-admin.modal show="handleOpen" title="Mark SOS as handled">
        <textarea wire:model="note" rows="3" class="w-full rounded-lg border-slate-300 text-sm" placeholder="What was done? (required)"></textarea>
        @error('note') <p class="text-sm text-red-600">{{ $message }}</p> @enderror
        <div class="mt-4 flex justify-end gap-2">
            <x-admin.button variant="ghost" wire:click="$set('handleOpen', false)">Cancel</x-admin.button>
            <x-admin.button variant="danger" wire:click="markHandled">Mark handled</x-admin.button>
        </div>
    </x-admin.modal>
</div>
