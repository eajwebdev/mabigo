<div wire:poll.15s>
    <x-admin.page-header title="SOS Alerts" subtitle="New alerts ring on every admin page. Call the passenger or driver and the LGU hotline, then mark handled.">
        <button type="button" data-enable-alerts class="btn btn-navy">Enable sound &amp; notifications</button>
    </x-admin.page-header>

    <x-admin.card :title="'Open ('.$open->count().')'" icon="siren" :padding="false" @class(['border-red-300!' => $open->isNotEmpty()])>
        <ul class="divide-y divide-line">
            @forelse ($open as $a)
                @php $who = $a->raised_by->value === 'driver' ? $a->driver?->displayName() : $a->guest?->name; $phone = $a->raised_by->value === 'driver' ? $a->driver?->user?->phone : $a->guest?->phone; $sosMap = json_encode(['markers' => [['lat' => $a->location->lat, 'lng' => $a->location->lng, 'color' => '#DC2626', 'title' => 'SOS']], 'zoom' => 16]); @endphp
                <li class="grid gap-5 p-5 md:grid-cols-3" wire:key="sos-{{ $a->id }}">
                    <div>
                        <span class="inline-flex items-center gap-2 rounded-full bg-red-600 px-3 py-1 text-xs font-semibold text-white"><x-icon name="siren" class="size-4" />{{ $a->raised_by->value === 'driver' ? 'Driver' : 'Passenger' }} SOS</span>
                        <p class="mt-3 text-xl font-bold">{{ $who }}</p>
                        <p class="text-sm text-ink-soft">{{ $a->created_at->format('M j, g:i:s A') }} ({{ $a->created_at->diffForHumans() }})</p>
                        @if ($a->ride)<a href="{{ route('admin.rides.show', $a->ride) }}" wire:navigate class="link inline-flex min-h-11 items-center text-sm">Ride {{ $a->ride->code }}</a>@endif
                        <div class="mt-2 flex flex-col gap-2">
                            <a href="tel:{{ $phone }}" class="btn btn-navy"><x-icon name="phone" class="size-4.5" />Call {{ \App\Support\PhoneNumber::display($phone) }}</a>
                            <x-admin.button variant="danger" icon="check" wire:click="startHandling({{ $a->id }})">Mark handled</x-admin.button>
                        </div>
                    </div>
                    <div class="md:col-span-2" wire:ignore>
                        <div data-static-map data-json="{{ $sosMap }}" class="h-72 w-full overflow-hidden rounded-xl border border-line"></div>
                    </div>
                </li>
            @empty
                <li><x-admin.empty icon="check-circle" title="No open SOS alerts" text="Everyone is safe. New alerts appear here and ring on every admin page." /></li>
            @endforelse
        </ul>
    </x-admin.card>

    <x-admin.card title="Recently handled" icon="check" class="mt-5" :padding="false">
        <ul class="divide-y divide-line text-sm">
            @forelse ($handled as $a)
                <li class="px-5 py-3"><p><span class="font-semibold">{{ $a->created_at->format('M j, g:i A') }}</span> <span class="text-ink-soft">{{ ucfirst($a->raised_by->value) }}, handled by {{ $a->handler?->name }}</span></p><p class="text-ink-soft">{{ $a->handled_note }}</p></li>
            @empty
                <li class="px-5 py-4 text-ink-soft">None yet.</li>
            @endforelse
        </ul>
    </x-admin.card>

    <x-admin.modal show="handleOpen" title="Mark SOS as handled">
        <label for="sos-note" class="block text-sm font-medium">What was done? (required)</label>
        <textarea id="sos-note" wire:model="note" rows="3" class="field mt-1.5"></textarea>
        @error('note') <p class="mt-1.5 text-sm text-red-700" role="alert">{{ $message }}</p> @enderror
        <div class="mt-5 flex justify-end gap-2">
            <x-admin.button variant="ghost" wire:click="$set('handleOpen', false)">Cancel</x-admin.button>
            <x-admin.button variant="danger" wire:click="markHandled" wire:loading.attr="disabled">Mark handled</x-admin.button>
        </div>
    </x-admin.modal>
</div>
