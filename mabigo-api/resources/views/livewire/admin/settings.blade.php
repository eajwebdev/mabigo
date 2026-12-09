<div>
    <x-admin.page-header title="Settings" subtitle="LGU-editable rules. Changes apply right away to the apps." />

    <div class="grid items-start gap-5 xl:grid-cols-2">
        <x-admin.card title="Rules for the apps" icon="settings">
            <form wire:submit="saveSettings" class="space-y-7">
                @foreach (\App\Livewire\Admin\SettingsPage::GROUPS as $group => $fields)
                    <fieldset class="space-y-4">
                        <legend class="mb-3 text-xs font-semibold tracking-wide text-ink-soft uppercase">{{ $group }}</legend>
                        <div class="grid gap-4 sm:grid-cols-2">
                            @foreach ($fields as $key => [$hint, $unit])
                                @php [$label, $type] = \App\Livewire\Admin\SettingsPage::EDITABLE[$key]; $missing = $type === 'text' && blank($values[$key] ?? null); @endphp
                                @if ($type === 'bool')
                                    <label id="setting-{{ $key }}" class="flex scroll-mt-24 items-start justify-between gap-4 rounded-xl border border-line px-4 py-3 sm:col-span-2 {{ $key === 'legal_approved' && ! ($values[$key] ?? false) ? 'border-amber-300 bg-amber-50/50' : '' }}">
                                        <span class="min-w-0"><span class="block text-sm font-medium">{{ $label }}</span>@if ($hint)<span class="mt-0.5 block text-xs text-ink-soft">{{ $hint }}</span>@endif</span>
                                        <span class="relative mt-0.5 inline-flex shrink-0"><input type="checkbox" role="switch" wire:model="values.{{ $key }}" class="peer h-7 w-12 appearance-none rounded-full border-0 bg-slate-300 bg-none! transition-colors checked:bg-pink! focus:ring-2 focus:ring-pink focus:ring-offset-2"><span class="pointer-events-none absolute left-1 top-1 size-5 rounded-full bg-white shadow transition-transform peer-checked:translate-x-5"></span></span>
                                    </label>
                                @else
                                    <div id="setting-{{ $key }}" class="scroll-mt-24 {{ $type === 'text' ? 'sm:col-span-2' : '' }}">
                                        <label for="values.{{ $key }}" class="flex items-center gap-2 text-sm font-medium">{{ $label }}
                                            @if ($missing)<span class="rounded-full bg-amber-100 px-2 py-0.5 text-[11px] font-semibold text-amber-900">Not set yet</span>@endif
                                        </label>
                                        <div class="relative mt-1.5">
                                            <input id="values.{{ $key }}" type="{{ $type === 'number' ? 'number' : 'text' }}" step="any" wire:model="values.{{ $key }}"
                                                   placeholder="{{ $type === 'text' ? ($key === 'lgu_hotline' ? 'e.g. 0917 123 4567' : 'e.g. Juan Dela Cruz, dpo@mabinay.gov.ph') : '' }}"
                                                   @class(['field', 'pr-20' => $unit, 'border-amber-300 bg-amber-50/40' => $missing])>
                                            @if ($unit)<span class="pointer-events-none absolute inset-y-0 right-3.5 flex items-center text-sm text-ink-soft">{{ $unit }}</span>@endif
                                        </div>
                                        @if ($hint)<p class="mt-1.5 text-xs text-ink-soft">{{ $hint }}</p>@endif
                                        @error('values.'.$key) <p class="mt-1.5 flex items-center gap-1.5 text-sm text-red-700" role="alert"><x-icon name="alert" class="size-4" />{{ $message }}</p> @enderror
                                    </div>
                                @endif
                            @endforeach
                        </div>
                    </fieldset>
                @endforeach
                <div class="sticky bottom-0 -mx-5 -mb-5 flex flex-wrap items-center gap-3 border-t border-line bg-white/95 px-5 py-4 backdrop-blur">
                    <x-admin.button type="submit" wire:loading.attr="disabled" wire:target="saveSettings">Save settings</x-admin.button>
                    <span wire:dirty wire:target="values" class="flex items-center gap-1.5 text-sm font-medium text-amber-800"><span class="size-2 rounded-full bg-amber-500"></span>Unsaved changes</span>
                    <span wire:loading wire:target="saveSettings" class="text-sm text-ink-soft">Saving…</span>
                </div>
            </form>
        </x-admin.card>

        <div class="space-y-5">
        <x-admin.card title="SMS (login codes, approvals, SOS)" icon="phone" id="sms" class="scroll-mt-24">
            @if ($smsConfigured)
                <p class="mb-4 flex items-center gap-2 rounded-xl bg-green-50 px-4 py-3 text-sm text-green-900"><x-icon name="check-circle" class="size-5 shrink-0" />SMS is set up. Drivers sign in with a code sent by SMS.</p>
            @else
                <div class="mb-4 rounded-xl bg-amber-50 px-4 py-3 text-sm text-amber-900">
                    <p class="flex items-center gap-2 font-semibold"><x-icon name="alert" class="size-5 shrink-0" />SMS is not set up yet</p>
                    <p class="mt-1">Until it is, drivers sign in with <strong>Continue with Google</strong> and type their number (not checked by SMS). Check each driver's number when you approve them. SOS and approval texts are not sent.</p>
                    @unless ($googleReady)<p class="mt-1 font-semibold">Google sign-in is not set up either (GOOGLE_CLIENT_ID in .env), so drivers cannot sign in yet.</p>@endunless
                </div>
            @endif
            <form wire:submit="saveSms" class="space-y-4">
                <x-admin.select label="Provider" name="smsProvider" wire:model.live="smsProvider">
                    @foreach (\App\Services\Sms\SmsGateway::PROVIDERS as $key => $label)<option value="{{ $key }}">{{ $label }}</option>@endforeach
                </x-admin.select>
                @if ($smsProvider !== 'log')
                    <div>
                        <x-admin.input label="API key" name="smsApiKey" type="password" autocomplete="new-password" wire:model="smsApiKey"
                                       :placeholder="$smsKeySaved ? '•••••••• saved (type to replace)' : ($smsKeyFromEnv ? 'Using the key from .env (type to replace)' : 'Paste the key from your provider')"
                                       :hint="$smsProvider === 'unisms' ? 'UniSMS: the Secret key (sk_…) from the UniSMS dashboard.' : 'Semaphore: the API key from semaphore.co > Account.'" />
                        @if ($smsKeySaved)<button type="button" wire:click="removeSmsKey" wire:confirm="Remove the saved API key?" class="link mt-1 text-xs">Remove saved key</button>@endif
                    </div>
                    <x-admin.input label="Sender name" name="smsSender" wire:model="smsSender" maxlength="11"
                                   :hint="$smsProvider === 'unisms' ? 'Your approved UniSMS sender ID. The free default sender reaches Globe and DITO only, not Smart/TNT.' : 'Empty = Semaphore\'s default sender. Use MABIGO once Semaphore approves it.'" />
                @endif
                <x-admin.button type="submit" wire:loading.attr="disabled" wire:target="saveSms">Save SMS settings</x-admin.button>
            </form>
            @if ($smsConfigured)
                <form wire:submit="sendTestSms" class="mt-5 border-t border-line pt-4">
                    <p class="text-sm font-medium">Send a test SMS</p>
                    <div class="mt-1.5 flex gap-2">
                        <input id="testPhone" type="tel" wire:model="testPhone" placeholder="09XX XXX XXXX" class="field flex-1">
                        <x-admin.button type="submit" variant="ghost" wire:loading.attr="disabled" wire:target="sendTestSms">Send</x-admin.button>
                    </div>
                    @error('testPhone') <p class="mt-1.5 flex items-center gap-1.5 text-sm text-red-700" role="alert"><x-icon name="alert" class="size-4" />{{ $message }}</p> @enderror
                </form>
            @endif
        </x-admin.card>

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
            <x-admin.card title="Barangays ({{ $barangays->count() }})" :padding="false" id="barangays" class="scroll-mt-24">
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
