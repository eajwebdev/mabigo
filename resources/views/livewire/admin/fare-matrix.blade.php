<div>
    <x-admin.page-header title="Fare Matrix" subtitle="LGU-approved fares. The newest row whose effective date has arrived is used for estimates." />
    <div class="grid gap-6 lg:grid-cols-3">
        <x-admin.card title="Fares" class="lg:col-span-2" :padding="false">
            <div class="overflow-x-auto">
                <table class="min-w-full text-sm">
                    <thead class="bg-slate-50 text-left text-xs uppercase tracking-wide text-slate-brand"><tr><th class="px-4 py-3">Vehicle</th><th class="px-4 py-3">Base</th><th class="px-4 py-3">Per km</th><th class="px-4 py-3">Minimum</th><th class="px-4 py-3">Effective</th><th class="px-4 py-3">Ordinance</th><th></th></tr></thead>
                    <tbody class="divide-y divide-slate-100">
                        @foreach ($rows as $row)
                            <tr wire:key="fare-{{ $row->id }}" class="{{ $current[$row->vehicle_type->value] === $row->id ? 'bg-green-50' : '' }}">
                                <td class="px-4 py-3 font-medium">{{ $row->vehicle_type->label() }} @if($current[$row->vehicle_type->value] === $row->id)<span class="ml-1 text-xs text-green-700">current</span>@endif</td>
                                <td class="px-4 py-3">₱{{ number_format($row->base_fare, 2) }}</td>
                                <td class="px-4 py-3">₱{{ number_format($row->per_km, 2) }}</td>
                                <td class="px-4 py-3">₱{{ number_format($row->minimum_fare, 2) }}</td>
                                <td class="px-4 py-3">{{ $row->effective_from->format('M j, Y') }}</td>
                                <td class="px-4 py-3">{{ $row->ordinance_no ?: '—' }}</td>
                                <td class="whitespace-nowrap px-4 py-3 text-right"><button wire:click="edit({{ $row->id }})" class="font-medium text-pink">Edit</button> <button wire:click="delete({{ $row->id }})" wire:confirm="Delete this fare row?" class="ml-2 text-slate-brand">Delete</button></td>
                            </tr>
                        @endforeach
                    </tbody>
                </table>
            </div>
        </x-admin.card>
        <x-admin.card :title="$editing ? 'Edit fare' : 'Add fare'">
            <form wire:submit="save" class="space-y-3">
                <select wire:model="vehicle_type" class="w-full rounded-lg border-slate-300 text-sm" aria-label="Vehicle type"><option value="habal_habal">Habal-habal</option><option value="pedicab">Pedicab</option></select>
                <x-admin.input label="Base fare (₱)" name="base_fare" type="number" step="0.01" wire:model="base_fare" />
                <x-admin.input label="Per km (₱)" name="per_km" type="number" step="0.01" wire:model="per_km" />
                <x-admin.input label="Minimum fare (₱)" name="minimum_fare" type="number" step="0.01" wire:model="minimum_fare" />
                <x-admin.input label="Effective from" name="effective_from" type="date" wire:model="effective_from" />
                <x-admin.input label="Ordinance no." name="ordinance_no" wire:model="ordinance_no" />
                <div class="flex gap-2"><x-admin.button type="submit" class="flex-1">Save</x-admin.button>@if($editing)<x-admin.button variant="ghost" wire:click="cancel">Cancel</x-admin.button>@endif</div>
            </form>
        </x-admin.card>
    </div>
</div>
