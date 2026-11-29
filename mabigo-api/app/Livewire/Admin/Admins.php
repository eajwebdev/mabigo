<?php

namespace App\Livewire\Admin;

use App\Enums\UserRole;
use App\Livewire\Admin\Concerns\AdminPage;
use App\Models\AuditLog;
use App\Models\User;
use Illuminate\Validation\Rule;
use Illuminate\Validation\Rules\Password;
use Livewire\Attributes\Layout;
use Livewire\Attributes\Title;
use Livewire\Component;

/** Super admins manage LGU admin accounts. */
#[Layout('components.layouts.admin')]
#[Title('Admins')]
class Admins extends Component
{
    use AdminPage;

    public string $name = '';

    public string $email = '';

    public string $role = 'admin';

    public string $password = '';

    public ?int $resetId = null;

    public string $newPassword = '';

    public function create(): void
    {
        abort_unless($this->admin()->isSuperAdmin(), 403);

        $data = $this->validate([
            'name' => ['required', 'string', 'max:150'],
            'email' => ['required', 'email', 'max:190', 'unique:users,email'],
            'role' => ['required', Rule::in([UserRole::Admin->value, UserRole::SuperAdmin->value])],
            'password' => ['required', Password::min(10)],
        ]);

        $user = User::query()->create($data + ['is_active' => true]);
        AuditLog::record('admin.created', $user, ['email' => $user->email, 'role' => $user->role->value]);

        $this->reset('name', 'email', 'password');
        $this->role = 'admin';
        session()->flash('status', 'Admin account created.');
    }

    public function toggleActive(int $id): void
    {
        abort_unless($this->admin()->isSuperAdmin(), 403);
        $user = User::query()->admins()->findOrFail($id);

        if ($user->is($this->admin())) {
            $this->addError('action', 'You cannot deactivate your own account.');

            return;
        }

        $user->update(['is_active' => ! $user->is_active]);
        AuditLog::record($user->is_active ? 'admin.activated' : 'admin.deactivated', $user);
    }

    public function changeRole(int $id, string $role): void
    {
        abort_unless($this->admin()->isSuperAdmin(), 403);
        $user = User::query()->admins()->findOrFail($id);

        if ($user->is($this->admin())) {
            $this->addError('action', 'You cannot change your own role.');

            return;
        }

        $user->update(['role' => UserRole::from($role)]);
        AuditLog::record('admin.role_changed', $user, ['role' => $role]);
    }

    public function resetPassword(): void
    {
        abort_unless($this->admin()->isSuperAdmin(), 403);
        $this->validate(['newPassword' => ['required', Password::min(10)]]);

        $user = User::query()->admins()->findOrFail($this->resetId);
        $user->update(['password' => $this->newPassword]);
        AuditLog::record('admin.password_reset', $user);

        $this->reset('resetId', 'newPassword');
        session()->flash('status', 'Password changed.');
    }

    public function render()
    {
        return view('livewire.admin.admins', [
            'admins' => User::query()->admins()->orderBy('name')->get(),
        ]);
    }
}
