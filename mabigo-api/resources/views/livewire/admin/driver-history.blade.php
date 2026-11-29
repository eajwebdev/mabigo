<div>
    <x-admin.page-header title="Driver History" subtitle="Replay where a driver went on a day. Trips in pink; gaps over 2 minutes while online in red." />

    <div class="mb-4 flex flex-wrap items-end gap-3">
        <div>
            <label class="block text-sm font-medium" for="h-driver">Driver</label>
            <select id="h-driver" wire:model.live="driver" class="mt-1 w-72 rounded-lg border-slate-300 text-sm">
                <option value="">Choose a driver…</option>
                @foreach ($drivers as $d)<option value="{{ $d->id }}">{{ $d->full_name }} · {{ $d->vehicleNumber() }}</option>@endforeach
            </select>
        </div>
        <div>
            <label class="block text-sm font-medium" for="h-date">Date</label>
            <input id="h-date" type="date" wire:model.live="date" max="{{ today()->toDateString() }}" class="mt-1 rounded-lg border-slate-300 text-sm">
        </div>
        @if ($selected)
            <a href="{{ route('admin.history.export', ['driver' => $selected->id, 'date' => $date]) }}" class="ml-auto rounded-lg bg-navy px-4 py-2.5 text-sm font-semibold text-white">Export CSV</a>
        @endif
    </div>

    @if (! $selected)
        <x-admin.card><p class="text-center text-slate-brand">Choose a driver and a date.</p></x-admin.card>
    @elseif (! $day['points'])
        <x-admin.card><p class="text-center text-slate-brand">No tracking points for {{ $selected->displayName() }} on {{ \Illuminate\Support\Carbon::parse($date)->format('M j, Y') }}.</p></x-admin.card>
    @else
        <div class="grid gap-6 lg:grid-cols-3" wire:key="history-{{ $selected->id }}-{{ $date }}">
            <div class="lg:col-span-2" wire:ignore data-history>
                <script type="application/json" data-history-json>@json($day)</script>
                <div class="overflow-hidden rounded-2xl border border-slate-200 bg-white shadow-sm">
                    <div data-map class="h-[60vh] min-h-80 w-full"></div>
                    <div class="flex items-center gap-3 border-t border-slate-100 p-3">
                        <button type="button" data-play class="min-h-11 rounded-lg bg-pink px-4 text-sm font-semibold text-white">Play</button>
                        <input type="range" data-slider min="0" value="0" class="flex-1 accent-pink" aria-label="Time">
                        <span data-clock class="w-24 text-right text-sm font-medium tabular-nums"></span>
                    </div>
                </div>
            </div>
            <div class="space-y-6">
                <x-admin.card title="Summary">
                    <dl class="space-y-2 text-sm">
                        <div class="flex justify-between"><dt class="text-slate-brand">Points</dt><dd class="font-medium">{{ $day['summary']['points'] }}</dd></div>
                        <div class="flex justify-between"><dt class="text-slate-brand">First / last</dt><dd class="font-medium">{{ \Illuminate\Support\Carbon::parse($day['summary']['first'])->format('g:i A') }} – {{ \Illuminate\Support\Carbon::parse($day['summary']['last'])->format('g:i A') }}</dd></div>
                        <div class="flex justify-between"><dt class="text-slate-brand">Distance</dt><dd class="font-medium">{{ $day['summary']['km'] }} km</dd></div>
                        <div class="flex justify-between"><dt class="text-slate-brand">Trips</dt><dd class="font-medium">{{ $day['summary']['trips'] }}</dd></div>
                        <div class="flex justify-between"><dt class="text-slate-brand">Gaps &gt; 2 min</dt><dd class="font-medium {{ $day['summary']['gaps'] ? 'text-red-600' : '' }}" data-gap-count>{{ $day['summary']['gaps'] }}</dd></div>
                    </dl>
                </x-admin.card>
                @if ($day['gaps'])
                    <x-admin.card title="Tracking gaps" :padding="false">
                        <ul class="divide-y divide-slate-100 text-sm">
                            @foreach ($day['gaps'] as $gap)
                                <li class="flex justify-between px-5 py-2 text-red-700"><span>{{ \Illuminate\Support\Carbon::parse($gap['from'])->format('g:i A') }} – {{ \Illuminate\Support\Carbon::parse($gap['to'])->format('g:i A') }}</span><span>{{ $gap['minutes'] }} min</span></li>
                            @endforeach
                        </ul>
                    </x-admin.card>
                @endif
                @if ($day['trips'])
                    <x-admin.card title="Trips" :padding="false">
                        <ul class="divide-y divide-slate-100 text-sm">
                            @foreach ($day['trips'] as $trip)
                                <li><a href="{{ route('admin.rides.show', $trip['id']) }}" wire:navigate class="flex justify-between px-5 py-2 hover:bg-slate-50"><span class="font-medium text-pink">{{ $trip['code'] }}</span><span class="text-slate-brand">{{ $trip['accepted_at'] ? \Illuminate\Support\Carbon::parse($trip['accepted_at'])->format('g:i A') : '' }}</span></a></li>
                            @endforeach
                        </ul>
                    </x-admin.card>
                @endif
            </div>
        </div>
    @endif
</div>
