<div>
    <x-admin.page-header title="Admins" subtitle="LGU staff who can sign in to this panel." />
    @error('action') <x-admin.alert tone="error">{{ $message }}</x-admin.alert> @enderror
    <div class="grid items-start gap-5 lg:grid-cols-3">
        <x-admin.card title="Accounts" icon="users" class="lg:col-span-2" :padding="false">
            <ul class="divide-y divide-line text-sm">
                @foreach ($admins as $a)
                    <li class="flex flex-col gap-3 px-5 py-4 sm:flex-row sm:items-center sm:justify-between" wire:key="adm-{{ $a->id }}">
                        <div class="flex min-w-0 items-center gap-3">
                            <x-admin.avatar :name="$a->name" />
                            <div class="min-w-0">
                                <p class="truncate font-semibold">{{ $a->name }} @unless ($a->is_active)<span class="ml-1 rounded-full bg-slate-100 px-2 py-0.5 text-xs font-medium text-ink-soft">Deactivated</span>@endunless</p>
                                <p class="truncate text-ink-soft">{{ $a->email }}</p>
                            </div>
                        </div>
                        <div class="flex flex-wrap items-center gap-2">
                            <select wire:change="changeRole({{ $a->id }}, $event.target.value)" class="field w-36" @disabled($a->is(auth()->user())) aria-label="Role of {{ $a->name }}">
                                <option value="admin" @selected($a->role->value === 'admin')>Admin</option>
                                <option value="super_admin" @selected($a->role->value === 'super_admin')>Super admin</option>
                            </select>
                            <x-admin.button variant="ghost" icon="key" wire:click="$set('resetId', {{ $a->id }})">Password</x-admin.button>
                            @unless ($a->is(auth()->user()))
                                <x-admin.button :variant="$a->is_active ? 'ghost' : 'success'" wire:click="toggleActive({{ $a->id }})">{{ $a->is_active ? 'Deactivate' : 'Activate' }}</x-admin.button>
                            @endunless
                        </div>
                    </li>
                @endforeach
            </ul>
        </x-admin.card>
        <div class="space-y-5">
            @if ($resetId)
                <x-admin.card title="Set a new password" icon="key">
                    <form wire:submit="resetPassword" class="space-y-4">
                        <x-admin.input label="New password" hint="At least 10 characters." name="newPassword" type="password" wire:model="newPassword" autocomplete="new-password" />
                        <div class="flex gap-2"><x-admin.button type="submit" class="flex-1">Save password</x-admin.button><x-admin.button variant="ghost" wire:click="$set('resetId', null)">Cancel</x-admin.button></div>
                    </form>
                </x-admin.card>
            @endif
            <x-admin.card title="New admin" icon="user-plus">
                <form wire:submit="create" class="space-y-4">
                    <x-admin.input label="Name" name="name" wire:model="name" autocomplete="off" />
                    <x-admin.input label="Email" name="email" type="email" wire:model="email" autocomplete="off" />
                    <x-admin.select label="Role" name="role" wire:model="role"><option value="admin">Admin</option><option value="super_admin">Super admin</option></x-admin.select>
                    <x-admin.input label="Temporary password" hint="At least 10 characters." name="password" type="password" wire:model="password" autocomplete="new-password" />
                    <x-admin.button type="submit" class="w-full">Create admin</x-admin.button>
                </form>
            </x-admin.card>
        </div>
    </div>
</div>
