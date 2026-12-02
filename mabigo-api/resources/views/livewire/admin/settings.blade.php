<div>
    <x-admin.page-header title="Settings" subtitle="LGU-editable rules. Changes apply right away to the apps." />

    <div class="grid items-start gap-5 xl:grid-cols-2">
        <x-admin.card title="Booking and tracking rules" icon="settings">
            <form wire:submit="saveSettings" class="space-y-5">
                <div class="grid gap-4 sm:grid-cols-2">
                    @foreach (\App\Livewire\Admin\SettingsPage::EDITABLE as $key => [$label, $type])
                        @if ($type !== 'bool')
                            <x-admin.input :label="$label" :name="'values.'.$key" :type="$type === 'number' ? 'number' : 'text'" step="any" wire:model="values.{{ $key }}" />
                        @endif
                    @endforeach
                </div>
                <div class="divide-y divide-line rounded-xl border border-line">
                    @foreach (\App\Livewire\Admin\SettingsPage::EDITABLE as $key => [$label, $type])
                        @if ($type === 'bool')
                            <label class="flex min-h-13 items-center justify-between gap-4 px-4 py-2 text-sm font-medium"><span>{{ $label }}</span>
                                <span class="relative inline-flex shrink-0"><input type="checkbox" role="switch" wire:model="values.{{ $key }}" class="peer h-7 w-12 appearance-none rounded-full border-0 bg-slate-300 bg-none! transition-colors checked:bg-pink! focus:ring-2 focus:ring-pink focus:ring-offset-2"><span class="pointer-events-none absolute left-1 top-1 size-5 rounded-full bg-white shadow transition-transform peer-checked:translate-x-5"></span></span>
                            </label>
                        @endif
                    @endforeach
                </div>
                <x-admin.button type="submit" class="w-full sm:w-auto" wire:loading.attr="disabled" wire:target="saveSettings">Save settings</x-admin.button>
            </form>
        </x-admin.card>

        <div class="space-y-5">
        <x-admin.card :title="$editKind ? ($editId ? 'Edit '.$editKind : 'Add '.$editKind) : 'Barangays and places'" icon="map-pin">
            @if ($editKind)
                <form wire:submit="saveLocation" class="space-y-4">
                    <x-admin.input label="Name" name="editName" wire:model="editName" />
                    @if ($editKind === 'place')
                        <x-admin.select label="Barangay" name="editBarangayId" wire:model="editBarangayId"><option value="">Choose a barangay…</option>@foreach ($barangays as $b)<option value="{{ $b->id }}">{{ $b->name }}</option>@endforeach</x-admin.select>
                        @error('editBarangayId') <p class="text-sm text-red-700" role="alert">{{ $message }}</p> @enderror
                    @endif
                    <p class="text-sm text-ink-soft">Click the map to place the pin.</p>
                    <div wire:ignore wire:key="picker-{{ $editKind }}-{{ $editId ?? 'new' }}" data-pin-picker data-lat-model="lat" data-lng-model="lng" data-lat="{{ $lat }}" data-lng="{{ $lng }}" class="h-72 w-full overflow-hidden rounded-xl border border-line"></div>
                    <p class="text-sm tabular-nums text-ink-soft">Pin: {{ $lat ?? '—' }}, {{ $lng ?? '—' }}</p>
                    @error('lat') <p class="text-sm text-red-700" role="alert">{{ $message }}</p> @enderror
                    <label class="flex min-h-11 items-center gap-3 text-sm"><input type="checkbox" wire:model="editActive" class="check"> Active</label>
                    <div class="flex gap-2"><x-admin.button type="submit">Save {{ $editKind }}</x-admin.button><x-admin.button variant="ghost" wire:click="cancelEdit">Cancel</x-admin.button></div>
                </form>
            @else
                <div class="flex flex-wrap gap-2"><x-admin.button variant="navy" icon="plus" wire:click="editBarangay">Add barangay</x-admin.button><x-admin.button variant="ghost" icon="plus" wire:click="editPlace">Add place</x-admin.button></div>
                <p class="mt-3 text-sm text-ink-soft">These appear in the passenger app's drop-off search. Check each pin against the official LGU list.</p>
            @endif
        </x-admin.card>

        <div class="grid gap-5 sm:grid-cols-2">
            <x-admin.card title="Barangays ({{ $barangays->count() }})" :padding="false">
                <ul class="max-h-96 divide-y divide-line overflow-y-auto text-sm">
                    @foreach ($barangays as $b)
                        <li class="flex items-center justify-between gap-2 py-1 pl-5 pr-2" wire:key="b-{{ $b->id }}"><span class="{{ $b->is_active ? '' : 'text-slate-500 line-through' }}">{{ $b->name }}<span class="block text-xs text-ink-soft">{{ $b->places_count }} {{ \Illuminate\Support\Str::plural('place', $b->places_count) }}</span></span><button type="button" wire:click="editBarangay({{ $b->id }})" class="icon-btn" aria-label="Edit {{ $b->name }}"><x-icon name="pencil" class="size-4" /></button></li>
                    @endforeach
                </ul>
            </x-admin.card>
            <x-admin.card title="Places ({{ $places->count() }})" :padding="false">
                <ul class="max-h-96 divide-y divide-line overflow-y-auto text-sm">
                    @foreach ($places as $p)
                        <li class="flex items-center justify-between gap-2 py-1 pl-5 pr-2" wire:key="p-{{ $p->id }}"><span class="{{ $p->is_active ? '' : 'text-slate-500 line-through' }}">{{ $p->name }}<span class="block text-xs text-ink-soft">{{ $p->barangay?->name }}</span></span><button type="button" wire:click="editPlace({{ $p->id }})" class="icon-btn" aria-label="Edit {{ $p->name }}"><x-icon name="pencil" class="size-4" /></button></li>
                    @endforeach
                </ul>
            </x-admin.card>
        </div>
        </div>
    </div>
</div>
