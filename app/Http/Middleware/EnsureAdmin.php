<?php

namespace App\Http\Middleware;

use App\Models\User;
use Closure;
use Illuminate\Http\Request;
use Illuminate\Support\Facades\Auth;
use Symfony\Component\HttpFoundation\Response;

/** `admin`: signed-in, active LGU admin (super_admin or admin). `admin:super` for super admins only. */
class EnsureAdmin
{
    public function handle(Request $request, Closure $next, ?string $level = null): Response
    {
        $user = $request->user();

        if (! $user instanceof User || ! $user->isAdmin() || ! $user->is_active) {
            if ($user !== null) {
                Auth::guard('web')->logout();
                $request->session()->invalidate();
            }

            return redirect()->guest(route('admin.login'));
        }

        if ($level === 'super' && ! $user->isSuperAdmin()) {
            abort(403, 'Only super admins can open this page.');
        }

        return $next($request);
    }
}
