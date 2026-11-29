<div>
    <x-admin.page-header title="Admins" subtitle="LGU staff who can sign in to this panel." />
    @error('action') <div class="mb-4 rounded-lg border border-red-200 bg-red-50 px-4 py-3 text-sm text-red-800">{{ $message }}</div> @enderror
    <div class="grid gap-6 lg:grid-cols-3">
        <x-admin.card title="Accounts" class="lg:col-span-2" :padding="false">
            <ul class="divide-y divide-slate-100 text-sm">
                @foreach ($admins as $a)
                    <li class="flex flex-col gap-2 px-5 py-3 sm:flex-row sm:items-center sm:justify-between" wire:key="adm-{{ $a->id }}">
                        <div><p class="font-medium {{ $a->is_active ? '' : 'text-slate-400 line-through' }}">{{ $a->name }}</p><p class="text-slate-brand">{{ $a->email }}</p></div>
                        <div class="flex flex-wrap items-center gap-2">
                            <select wire:change="changeRole({{ $a->id }}, $event.target.value)" class="rounded-lg border-slate-300 py-1.5 text-sm" @disabled($a->is(auth()->user())) aria-label="Role">
                                <option value="admin" @selected($a->role->value === 'admin')>Admin</option>
                                <option value="super_admin" @selected($a->role->value === 'super_admin')>Super admin</option>
                            </select>
                            <x-admin.button variant="ghost" wire:click="$set('resetId', {{ $a->id }})">Password</x-admin.button>
                            @unless ($a->is(auth()->user()))
                                <x-admin.button :variant="$a->is_active ? 'ghost' : 'success'" wire:click="toggleActive({{ $a->id }})">{{ $a->is_active ? 'Deactivate' : 'Activate' }}</x-admin.button>
                            @endunless
                        </div>
                    </li>
                @endforeach
            </ul>
        </x-admin.card>
        <div class="space-y-6">
            <x-admin.card title="New admin">
                <form wire:submit="create" class="space-y-3">
                    <x-admin.input label="Name" name="name" wire:model="name" />
                    <x-admin.input label="Email" name="email" type="email" wire:model="email" />
                    <select wire:model="role" class="w-full rounded-lg border-slate-300 text-sm" aria-label="Role"><option value="admin">Admin</option><option value="super_admin">Super admin</option></select>
                    <x-admin.input label="Temporary password (min 10)" name="password" type="password" wire:model="password" autocomplete="new-password" />
                    <x-admin.button type="submit" class="w-full">Create</x-admin.button>
                </form>
            </x-admin.card>
            @if ($resetId)
                <x-admin.card title="Set a new password">
                    <form wire:submit="resetPassword" class="space-y-3">
                        <x-admin.input label="New password (min 10)" name="newPassword" type="password" wire:model="newPassword" autocomplete="new-password" />
                        <div class="flex gap-2"><x-admin.button type="submit">Save</x-admin.button><x-admin.button variant="ghost" wire:click="$set('resetId', null)">Cancel</x-admin.button></div>
                    </form>
                </x-admin.card>
            @endif
        </div>
    </div>
</div>
