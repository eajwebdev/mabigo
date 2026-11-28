<div>
    <x-admin.page-header title="Settings" subtitle="LGU-editable rules. Changes apply right away to the apps." />

    <div class="grid gap-6 lg:grid-cols-2">
        <x-admin.card title="Booking & tracking rules">
            <form wire:submit="saveSettings" class="space-y-3">
                @foreach (\App\Livewire\Admin\SettingsPage::EDITABLE as $key => [$label, $type])
                    @if ($type === 'bool')
                        <label class="flex min-h-11 items-center justify-between gap-3 text-sm"><span>{{ $label }}</span><input type="checkbox" wire:model="values.{{ $key }}" class="size-5 rounded border-slate-300 text-pink focus:ring-pink"></label>
                    @else
                        <x-admin.input :label="$label" :name="'values.'.$key" :type="$type === 'number' ? 'number' : 'text'" step="any" wire:model="values.{{ $key }}" />
                    @endif
                @endforeach
                <x-admin.button type="submit">Save settings</x-admin.button>
            </form>
        </x-admin.card>

        <x-admin.card :title="$editKind ? ($editId ? 'Edit '.$editKind : 'Add '.$editKind) : 'Barangays & places'">
            @if ($editKind)
                <form wire:submit="saveLocation" class="space-y-3">
                    <x-admin.input label="Name" name="editName" wire:model="editName" />
                    @if ($editKind === 'place')
                        <select wire:model="editBarangayId" class="w-full rounded-lg border-slate-300 text-sm" aria-label="Barangay"><option value="">Barangay…</option>@foreach ($barangays as $b)<option value="{{ $b->id }}">{{ $b->name }}</option>@endforeach</select>
                        @error('editBarangayId') <p class="text-sm text-red-600">{{ $message }}</p> @enderror
                    @endif
                    <p class="text-sm text-slate-brand">Click the map to place the pin.</p>
                    <div wire:ignore wire:key="picker-{{ $editKind }}-{{ $editId ?? 'new' }}" data-pin-picker data-lat-model="lat" data-lng-model="lng" data-lat="{{ $lat }}" data-lng="{{ $lng }}" class="h-64 w-full overflow-hidden rounded-xl border border-slate-200"></div>
                    <p class="text-xs text-slate-brand">Pin: {{ $lat ?? '—' }}, {{ $lng ?? '—' }}</p>
                    @error('lat') <p class="text-sm text-red-600">{{ $message }}</p> @enderror
                    <label class="flex items-center gap-2 text-sm"><input type="checkbox" wire:model="editActive" class="rounded border-slate-300 text-pink"> Active</label>
                    <div class="flex gap-2"><x-admin.button type="submit">Save</x-admin.button><x-admin.button variant="ghost" wire:click="cancelEdit">Cancel</x-admin.button></div>
                </form>
            @else
                <div class="flex gap-2"><x-admin.button variant="navy" wire:click="editBarangay">Add barangay</x-admin.button><x-admin.button variant="ghost" wire:click="editPlace">Add place</x-admin.button></div>
                <p class="mt-3 text-xs text-amber-700">Placeholder barangay coordinates are marked TODO until the LGU provides the official list.</p>
            @endif
        </x-admin.card>

        <x-admin.card title="Barangays ({{ $barangays->count() }})" :padding="false">
            <ul class="max-h-96 divide-y divide-slate-100 overflow-y-auto text-sm">
                @foreach ($barangays as $b)
                    <li class="flex items-center justify-between px-5 py-2" wire:key="b-{{ $b->id }}"><span class="{{ $b->is_active ? '' : 'text-slate-400 line-through' }}">{{ $b->name }} <span class="text-xs text-slate-brand">· {{ $b->places_count }} places</span></span><button wire:click="editBarangay({{ $b->id }})" class="font-medium text-pink">Edit</button></li>
                @endforeach
            </ul>
        </x-admin.card>
        <x-admin.card title="Places ({{ $places->count() }})" :padding="false">
            <ul class="max-h-96 divide-y divide-slate-100 overflow-y-auto text-sm">
                @foreach ($places as $p)
                    <li class="flex items-center justify-between px-5 py-2" wire:key="p-{{ $p->id }}"><span class="{{ $p->is_active ? '' : 'text-slate-400 line-through' }}">{{ $p->name }} <span class="text-xs text-slate-brand">· {{ $p->barangay?->name }}</span></span><button wire:click="editPlace({{ $p->id }})" class="font-medium text-pink">Edit</button></li>
                @endforeach
            </ul>
        </x-admin.card>
    </div>
</div>
