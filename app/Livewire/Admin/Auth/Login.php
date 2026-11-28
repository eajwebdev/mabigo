<?php

namespace App\Livewire\Admin\Auth;

use App\Models\AuditLog;
use App\Models\User;
use Illuminate\Support\Facades\Auth;
use Illuminate\Support\Facades\RateLimiter;
use Illuminate\Support\Str;
use Livewire\Attributes\Layout;
use Livewire\Attributes\Title;
use Livewire\Attributes\Validate;
use Livewire\Component;

#[Layout('components.layouts.guest')]
#[Title('Sign in')]
class Login extends Component
{
    #[Validate('required|email')]
    public string $email = '';

    #[Validate('required|string')]
    public string $password = '';

    public bool $remember = false;

    public function login()
    {
        $this->validate();

        $key = 'admin-login:'.Str::lower($this->email).'|'.request()->ip();

        if (RateLimiter::tooManyAttempts($key, 5)) {
            $this->addError('email', 'Too many attempts. Try again in '.RateLimiter::availableIn($key).' seconds.');

            return null;
        }

        $user = User::query()->where('email', Str::lower(trim($this->email)))->first();

        $ok = $user !== null
            && $user->isAdmin()
            && $user->is_active
            && Auth::guard('web')->attempt(['email' => $user->email, 'password' => $this->password], $this->remember);

        if (! $ok) {
            RateLimiter::hit($key, 60);
            $this->addError('email', 'These credentials do not match an active admin account.');
            $this->password = '';

            return null;
        }

        RateLimiter::clear($key);
        session()->regenerate();
        AuditLog::record('admin.login', $user, [], $user->id);

        return $this->redirectIntended(route('admin.dashboard'), navigate: false);
    }

    public function render()
    {
        return view('livewire.admin.auth.login');
    }
}
