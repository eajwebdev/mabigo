<div>
    <x-admin.page-header title="Driver History" subtitle="Replay where a driver went on a day." />

    <x-admin.card class="mb-5">
        <div class="flex flex-wrap items-end gap-3">
            <div class="w-full sm:w-80"><x-admin.select label="Driver" name="h-driver" wire:model.live="driver">
                <option value="">Choose a driver…</option>
                @foreach ($drivers as $d)<option value="{{ $d->id }}">{{ $d->full_name }}, {{ $d->vehicleNumber() }}</option>@endforeach
            </x-admin.select></div>
            <div class="w-full sm:w-48"><x-admin.input label="Date" name="h-date" type="date" wire:model.live="date" max="{{ today()->toDateString() }}" /></div>
            @if ($selected)
                <a href="{{ route('admin.history.export', ['driver' => $selected->id, 'date' => $date]) }}" class="btn btn-navy sm:ml-auto"><x-icon name="download" class="size-4.5" />Export CSV</a>
            @endif
        </div>
    </x-admin.card>

    @if (! $selected)
        <x-admin.card :padding="false"><x-admin.empty icon="history" title="Choose a driver and a date" text="The route for that day will appear here, with trips marked." /></x-admin.card>
    @elseif (! $day['points'])
        <x-admin.card :padding="false"><x-admin.empty icon="map-pin" :title="'No tracking points on '.\Illuminate\Support\Carbon::parse($date)->format('M j, Y')" :text="$selected->displayName().' was not online that day. Drivers are only tracked while online.'" /></x-admin.card>
    @else
        <div class="grid items-start gap-5 lg:grid-cols-3" wire:key="history-{{ $selected->id }}-{{ $date }}">
            <div class="lg:col-span-2" wire:ignore data-history>
                <script type="application/json" data-history-json>@json($day)</script>
                <div class="overflow-hidden rounded-2xl border border-line bg-white shadow-card">
                    <div data-map class="h-[60vh] min-h-80 w-full"></div>
                    <div class="flex items-center gap-4 border-t border-line p-4">
                        <button type="button" data-play class="btn btn-primary min-w-24">Play</button>
                        <input type="range" data-slider min="0" value="0" class="h-11 flex-1 accent-pink" aria-label="Time">
                        <span data-clock class="w-24 text-right text-sm font-semibold tabular-nums"></span>
                    </div>
                    <div class="flex flex-wrap gap-x-5 gap-y-1 border-t border-line px-4 py-3 text-sm text-ink-soft">
                        <span class="inline-flex items-center gap-2"><span class="h-1 w-5 rounded-full bg-pink"></span>On a trip</span>
                        <span class="inline-flex items-center gap-2"><span class="h-1 w-5 rounded-full bg-navy-deep"></span>Waiting</span>
                        <span class="inline-flex items-center gap-2"><span class="w-5 border-t-2 border-dashed border-red-500"></span>Gap over 2 minutes</span>
                    </div>
                </div>
            </div>
            <div class="space-y-5">
                <x-admin.card title="Summary" icon="info">
                    <x-admin.facts :items="[
                        'Tracking points' => number_format($day['summary']['points']),
                        'First and last' => \Illuminate\Support\Carbon::parse($day['summary']['first'])->format('g:i A').' – '.\Illuminate\Support\Carbon::parse($day['summary']['last'])->format('g:i A'),
                        'Distance' => $day['summary']['km'].' km',
                        'Trips' => $day['summary']['trips'],
                    ]" />
                    <p class="mt-2 flex justify-between border-t border-line pt-2 text-sm"><span class="text-ink-soft">Gaps over 2 min</span><span class="font-semibold {{ $day['summary']['gaps'] ? 'text-red-700' : '' }}" data-gap-count>{{ $day['summary']['gaps'] }}</span></p>
                </x-admin.card>
                @if ($day['gaps'])
                    <x-admin.card title="Tracking gaps" icon="alert" :padding="false">
                        <ul class="max-h-72 divide-y divide-line overflow-y-auto text-sm">
                            @foreach ($day['gaps'] as $gap)
                                <li class="flex justify-between px-5 py-2.5"><span>{{ \Illuminate\Support\Carbon::parse($gap['from'])->format('g:i A') }} – {{ \Illuminate\Support\Carbon::parse($gap['to'])->format('g:i A') }}</span><span class="font-medium text-red-700">{{ $gap['minutes'] }} min</span></li>
                            @endforeach
                        </ul>
                    </x-admin.card>
                @endif
                @if ($day['trips'])
                    <x-admin.card title="Trips" icon="route" :padding="false">
                        <ul class="max-h-72 divide-y divide-line overflow-y-auto text-sm">
                            @foreach ($day['trips'] as $trip)
                                <li><a href="{{ route('admin.rides.show', $trip['id']) }}" wire:navigate class="flex min-h-11 items-center justify-between px-5 hover:bg-slate-50"><span class="font-semibold text-pink">{{ $trip['code'] }}</span><span class="text-ink-soft">{{ $trip['accepted_at'] ? \Illuminate\Support\Carbon::parse($trip['accepted_at'])->format('g:i A') : '' }}</span></a></li>
                            @endforeach
                        </ul>
                    </x-admin.card>
                @endif
            </div>
        </div>
    @endif
</div>
