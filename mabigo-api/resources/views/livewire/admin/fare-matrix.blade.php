<div>
    <x-admin.page-header title="Fare Matrix" subtitle="LGU-approved fares. The newest row whose effective date has arrived is used for estimates." />
    <div class="grid items-start gap-5 lg:grid-cols-3">
        <x-admin.card title="Fares" icon="peso" class="lg:col-span-2" :padding="false">
            <div class="overflow-x-auto">
                <table class="data-table stack">
                    <thead><tr><th>Vehicle</th><th class="text-right">Base</th><th class="text-right">Per km</th><th class="text-right">Minimum</th><th>Effective</th><th>Ordinance</th><th><span class="sr-only">Actions</span></th></tr></thead>
                    <tbody>
                        @forelse ($rows as $row)
                            @php $isCurrent = $current[$row->vehicle_type->value] === $row->id; @endphp
                            <tr wire:key="fare-{{ $row->id }}" @class(['bg-green-50/60' => $isCurrent])>
                                <td class="lead"><span class="flex items-center gap-3"><x-icon :name="$row->vehicle_type->value === 'pedicab' ? 'pedicab' : 'motorbike'" class="size-5 text-navy-deep" /><span class="font-semibold whitespace-nowrap">{{ $row->vehicle_type->label() }}</span>@if($isCurrent)<span class="whitespace-nowrap rounded-full bg-green-100 px-2 py-0.5 text-xs font-semibold text-green-800">In use</span>@endif</span></td>
                                <td data-label="Base" class="text-right tabular-nums">₱{{ number_format($row->base_fare, 2) }}</td>
                                <td data-label="Per km" class="text-right tabular-nums">₱{{ number_format($row->per_km, 2) }}</td>
                                <td data-label="Minimum" class="text-right tabular-nums">₱{{ number_format($row->minimum_fare, 2) }}</td>
                                <td data-label="Effective" class="whitespace-nowrap">{{ $row->effective_from->format('M j, Y') }}</td>
                                <td data-label="Ordinance">@if (\App\Support\LguSetup::isReal($row->ordinance_no)){{ $row->ordinance_no }}@else<span class="inline-flex items-center gap-1 whitespace-nowrap rounded-full bg-amber-100 px-2 py-0.5 text-xs font-semibold text-amber-900"><x-icon name="alert" class="size-3.5" />Missing</span>@endif</td>
                                <td><span class="flex justify-end"><button type="button" wire:click="edit({{ $row->id }})" class="icon-btn" aria-label="Edit fare" title="Edit"><x-icon name="pencil" class="size-4.5" /></button><button type="button" wire:click="delete({{ $row->id }})" wire:confirm="Delete this fare row?" class="icon-btn hover:text-red-700" aria-label="Delete fare" title="Delete"><x-icon name="trash" class="size-4.5" /></button></span></td>
                            </tr>
                        @empty
                            <tr><td colspan="7"><x-admin.empty icon="peso" title="No fares yet" text="Add the fares from the LGU ordinance." class="w-full" /></td></tr>
                        @endforelse
                    </tbody>
                </table>
            </div>
        </x-admin.card>
        <x-admin.card :title="$editing ? 'Edit fare' : 'Add fare'" :icon="$editing ? 'pencil' : 'plus'">
            <form wire:submit="save" class="space-y-4">
                <x-admin.select label="Vehicle" name="vehicle_type" wire:model="vehicle_type"><option value="habal_habal">Habal-habal</option><option value="pedicab">Pedicab</option></x-admin.select>
                <div class="grid grid-cols-2 gap-3">
                    <x-admin.input label="Base fare (₱)" name="base_fare" type="number" step="0.01" min="0" wire:model="base_fare" />
                    <x-admin.input label="Per km (₱)" name="per_km" type="number" step="0.01" min="0" wire:model="per_km" />
                </div>
                <x-admin.input label="Minimum fare (₱)" name="minimum_fare" type="number" step="0.01" min="0" wire:model="minimum_fare" />
                <x-admin.input label="Effective from" name="effective_from" type="date" wire:model="effective_from" />
                <x-admin.input label="Ordinance no." name="ordinance_no" wire:model="ordinance_no" hint="Fares appear on the public site only with an ordinance number." />
                {{-- Live example so staff can sanity-check the numbers before saving. --}}
                <div class="rounded-xl bg-slate-50 px-4 py-3 text-sm" x-data
                     x-show="$wire.base_fare !== '' && $wire.base_fare !== null && $wire.per_km !== '' && $wire.per_km !== null" x-cloak>
                    <p class="text-xs font-semibold text-ink-soft">Passengers will see</p>
                    <ul class="mt-1.5 space-y-0.5 tabular-nums">
                        <template x-for="km in [1, 3, 5, 10]" :key="km">
                            <li class="flex justify-between"><span x-text="km + ' km ride'"></span>
                                <span class="font-semibold" x-text="'₱' + Math.max(Number($wire.minimum_fare || 0), Number($wire.base_fare) + Number($wire.per_km) * km).toFixed(2)"></span></li>
                        </template>
                    </ul>
                </div>
                <div class="flex gap-2"><x-admin.button type="submit" class="flex-1">Save fare</x-admin.button>@if($editing)<x-admin.button variant="ghost" wire:click="cancel">Cancel</x-admin.button>@endif</div>
            </form>
        </x-admin.card>
    </div>
</div>
