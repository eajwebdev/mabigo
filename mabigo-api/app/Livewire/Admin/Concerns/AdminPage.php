<?php

namespace App\Livewire\Admin\Concerns;

use App\Exceptions\ApiException;
use App\Models\User;
use Closure;

/** Shared helpers for admin Livewire pages. */
trait AdminPage
{
    protected function admin(): User
    {
        /** @var User $user */
        $user = auth()->user();
        abort_unless($user?->isAdmin() && $user->is_active, 403);

        return $user;
    }

    /** Run a business action; show rule violations as a page error instead of crashing. */
    protected function attempt(Closure $action, ?string $success = null): bool
    {
        try {
            $action();
        } catch (ApiException $e) {
            $this->addError('action', $e->getMessage());

            return false;
        }

        if ($success) {
            session()->flash('status', $success);
        }

        return true;
    }
}
