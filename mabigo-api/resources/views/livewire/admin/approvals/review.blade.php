@php
    use App\Enums\DocumentType as T;
    // Typed data shown next to the matching photo (Prompt 04).
    $facts = function (T $type) use ($d) {
        return match ($type) {
            T::LicenseFront, T::LicenseBack => [
                'License no.' => $d->license_no,
                'Expires' => $d->license_expires_at?->format('M j, Y').($d->license_expires_at && $d->license_expires_at->lte(today()) ? ' (EXPIRED)' : ''),
                'Restrictions' => $d->license_restriction_codes,
                'Name' => $d->full_name,
            ],
            T::SelfieWithLicense, T::ProfilePhoto => [
                'Name' => $d->full_name,
                'Birthdate' => $d->birthdate ? $d->birthdate->format('M j, Y').' ('.$d->birthdate->age.' yrs)' : null,
            ],
            T::VehiclePhoto, T::OrCr => [
                'Vehicle' => $d->vehicle_type?->label(),
                $d->vehicle_type?->value === 'pedicab' ? 'Body no.' : 'Plate no.' => $d->vehicleNumber(),
                'Make / color' => trim(($d->vehicle_make ?? '').' / '.($d->vehicle_color ?? ''), ' /'),
            ],
            T::LguPermit => ['Permit no.' => $d->lgu_permit_no],
        };
    };
    $accepted = collect($types)->filter(fn ($t) => $documents->get($t->value)?->status->value === 'accepted')->count();
@endphp
<div x-data="{ zoom: null, title: '', rotate: 0, scale: 1 }">
    <x-admin.page-header :title="$d->displayName()" :subtitle="($d->vehicle_type?->label() ?? 'no vehicle').', submitted '.($d->submitted_at?->diffForHumans() ?? '—')" :back="route('admin.approvals')" back-label="Back to queue">
        <x-admin.badge :status="$d->status" class="text-sm" />
    </x-admin.page-header>

    @error('action')
        <x-admin.alert tone="error">{{ $message }}</x-admin.alert>
    @enderror

    <div class="grid gap-5 xl:grid-cols-3">
        {{-- Documents side by side --}}
        <div class="grid content-start gap-4 md:grid-cols-2 xl:col-span-2">
            @foreach ($types as $type)
                @php $doc = $documents->get($type->value); $state = $doc?->status->value; @endphp
                <section class="flex flex-col overflow-hidden rounded-2xl border-2 bg-white shadow-card {{ $state === 'accepted' ? 'border-green-600/60' : ($state === 'rejected' ? 'border-red-500/60' : 'border-line') }}" data-doc="{{ $type->value }}">
                    <header class="flex min-h-13 items-center justify-between gap-2 px-4 py-2.5">
                        <h3 class="font-semibold">{{ $type->label() }}</h3>
                        @if ($doc) <x-admin.badge :status="$doc->status" /> @else <span class="text-xs font-semibold text-red-700">Missing</span> @endif
                    </header>
                    @if ($doc)
                        @php $url = $doc->signedUrl(30); @endphp
                        <button type="button" class="group relative block bg-slate-100" @click="zoom = @js($url); title = @js($type->label()); rotate = 0; scale = 1" aria-label="Zoom {{ $type->label() }}">
                            <img src="{{ $url }}" alt="{{ $type->label() }} photo" class="h-60 w-full object-contain" loading="lazy">
                            <span class="absolute bottom-2 right-2 flex size-10 items-center justify-center rounded-xl bg-navy/80 text-white"><x-icon name="zoom-in" /></span>
                        </button>
                    @else
                        <div class="flex h-60 flex-col items-center justify-center gap-2 bg-slate-50 text-sm text-ink-soft"><x-icon name="camera" class="size-7" />Not uploaded yet</div>
                    @endif
                    <x-admin.facts :items="$facts($type)" class="px-4 py-3" />
                    @if ($doc)
                        {{-- Reasons stay hidden until "Reject" is pressed: one decision at a time. --}}
                        <div class="mt-auto space-y-3 border-t border-line bg-slate-50/60 px-4 py-3"
                             x-data="{ rejecting: @js($errors->has('reject.'.$type->value)), editing: @js($state === null || $state === 'pending') }"
                             wire:key="decide-{{ $type->value }}-{{ $state }}">
                            @if ($state === 'rejected')
                                <p class="flex items-start gap-2 text-sm font-medium text-red-800"><x-icon name="x" class="mt-0.5 size-4 shrink-0" />Rejected: {{ $doc->reject_reason }}</p>
                            @elseif ($state === 'accepted')
                                <p class="flex items-center gap-2 text-sm font-medium text-green-800"><x-icon name="check-circle" class="size-4.5 shrink-0" />Looks good. Accepted.</p>
                            @endif

                            @if (in_array($state, ['accepted', 'rejected'], true))
                                <button type="button" x-show="!editing" @click="editing = true" class="link text-sm">Change decision</button>
                            @endif

                            <div x-show="editing" @if (in_array($state, ['accepted', 'rejected'], true)) x-cloak @endif class="space-y-3">
                                <div x-show="rejecting" x-cloak class="space-y-2.5">
                                    <p class="text-xs font-semibold text-ink-soft">What is wrong with this photo?</p>
                                    <div class="flex flex-wrap gap-1.5">
                                        @foreach (\App\Livewire\Admin\Approvals\Review::reasonsFor($type) as $reason)
                                            <button type="button" wire:click="quickReason('{{ $type->value }}', @js($reason))"
                                                    @class(['min-h-9 rounded-full border px-3 text-xs font-medium transition-colors',
                                                        'border-red-300 bg-red-50 text-red-800' => ($rejectReasons[$type->value] ?? null) === $reason,
                                                        'border-line bg-white hover:border-slate-400' => ($rejectReasons[$type->value] ?? null) !== $reason])>{{ $reason }}</button>
                                        @endforeach
                                    </div>
                                    <input type="text" wire:model="rejectReasons.{{ $type->value }}" placeholder="Or type a reason the driver will see" class="field" aria-label="Reject reason for {{ $type->label() }}">
                                    @error('reject.'.$type->value) <p class="text-sm text-red-700" role="alert">{{ $message }}</p> @enderror
                                    <div class="grid grid-cols-2 gap-2">
                                        <x-admin.button variant="ghost" @click="rejecting = false">Cancel</x-admin.button>
                                        <x-admin.button variant="danger" icon="x" wire:click="rejectDocument('{{ $type->value }}')">Reject photo</x-admin.button>
                                    </div>
                                </div>
                                <div x-show="!rejecting" class="grid grid-cols-2 gap-2">
                                    <x-admin.button variant="ghost" icon="x" @click="rejecting = true" class="text-red-700">Reject</x-admin.button>
                                    <x-admin.button variant="success" icon="check" wire:click="acceptDocument('{{ $type->value }}')">Accept</x-admin.button>
                                </div>
                            </div>
                        </div>
                    @endif
                </section>
            @endforeach
        </div>

        {{-- Driver details + decision --}}
        <div class="space-y-5 xl:sticky xl:top-20 xl:self-start">
            <x-admin.card title="Decision" icon="shield-check">
                <div class="mb-4">
                    <p class="flex justify-between text-sm"><span class="text-ink-soft">Documents accepted</span><span class="font-semibold">{{ $accepted }} of {{ count($types) }}</span></p>
                    <div class="mt-2 h-2 overflow-hidden rounded-full bg-green-100" role="progressbar" aria-valuenow="{{ $accepted }}" aria-valuemin="0" aria-valuemax="{{ count($types) }}" aria-label="Documents accepted"><div class="h-full rounded-full bg-green-700" style="width: {{ count($types) ? round($accepted / count($types) * 100) : 0 }}%"></div></div>
                </div>
                @if ($blockers)
                    <div class="mb-4 rounded-xl border border-amber-200 bg-amber-50 p-3 text-sm text-amber-950" data-approve-blockers>
                        <p class="font-semibold">Before you can approve:</p>
                        <ul class="mt-1 list-disc space-y-0.5 pl-5">@foreach ($blockers as $b)<li>{{ $b }}</li>@endforeach</ul>
                    </div>
                @else
                    <div class="mb-4 flex items-center gap-2 rounded-xl border border-green-200 bg-green-50 p-3 text-sm font-medium text-green-900">
                        <x-icon name="check-circle" class="size-5 shrink-0" />Every document is accepted. Ready to approve.
                    </div>
                @endif
                <div class="flex flex-col gap-2">
                    <x-admin.button variant="success" icon="check-circle" wire:click="openConfirm('approve')" :disabled="(bool) $blockers" data-approve class="min-h-12">Approve driver</x-admin.button>
                    <x-admin.button variant="ghost" icon="rotate" wire:click="openConfirm('resubmit')" :disabled="$rejectedCount === 0" :title="$rejectedCount === 0 ? 'Reject at least one photo first' : null">Ask to re-upload {{ $rejectedCount ? '('.$rejectedCount.')' : '' }}</x-admin.button>
                    @if ($rejectedCount === 0)
                        <p class="text-center text-xs text-ink-soft">Reject a photo to ask the driver to re-upload it.</p>
                    @endif
                </div>
                <div class="mt-4 border-t border-line pt-3">
                    <button type="button" wire:click="openConfirm('reject')" class="flex min-h-11 w-full items-center justify-center gap-2 rounded-xl text-sm font-semibold text-red-700 hover:bg-red-50">
                        <x-icon name="x" class="size-4.5" />Reject whole application
                    </button>
                </div>
            </x-admin.card>

            <x-admin.card title="Details" icon="user">
                <x-admin.facts :items="[
                    'Mobile' => \App\Support\PhoneNumber::display($d->user?->phone).($d->user && $d->user->phone_verified_at === null ? ' (not verified by SMS: call to check)' : ''),
                    'Google account' => $d->user?->google_email,
                    'Birthdate' => $d->birthdate?->format('M j, Y').($d->birthdate ? ' ('.$d->birthdate->age.')' : ''),
                    'Barangay' => $d->barangay?->name,
                    'Address' => $d->address,
                    'Emergency contact' => trim(($d->emergency_contact_name ?? '').' '.\App\Support\PhoneNumber::display($d->emergency_contact_phone)),
                    'Tracking consent' => $d->consent_tracking_at?->format('M j, Y g:i A'),
                    'Privacy consent' => $d->consent_privacy_at?->format('M j, Y g:i A'),
                ]" />
            </x-admin.card>

            <x-admin.card title="Status history" icon="history" :padding="false">
                <ol class="divide-y divide-line text-sm">
                    @forelse ($d->statusLogs as $log)
                        <li class="px-5 py-2.5">
                            <p class="font-medium">{{ ucfirst($log->to_status) }}</p>
                            <p class="text-xs text-ink-soft">{{ $log->created_at?->format('M j, g:i A') }}, {{ $log->changer?->name ?? 'system or driver' }}</p>
                            @if ($log->reason)<p class="mt-0.5 text-ink-soft">{{ $log->reason }}</p>@endif
                        </li>
                    @empty
                        <li class="px-5 py-4 text-ink-soft">No history.</li>
                    @endforelse
                </ol>
            </x-admin.card>
        </div>
    </div>

    {{-- Zoom / rotate viewer --}}
    <div x-show="zoom" x-cloak x-trap.noscroll="zoom !== null" class="on-navy fixed inset-0 z-50 flex flex-col bg-navy/95" role="dialog" aria-modal="true" aria-label="Document viewer" @keydown.escape.window="zoom = null">
        <div class="flex items-center gap-2 p-3 text-white">
            <p class="mr-auto px-2 font-semibold" x-text="title"></p>
            <button type="button" class="flex size-11 items-center justify-center rounded-xl bg-white/10 hover:bg-white/20" @click="scale = Math.max(0.5, scale - 0.25)" aria-label="Zoom out"><x-icon name="zoom-out" /></button>
            <button type="button" class="flex size-11 items-center justify-center rounded-xl bg-white/10 hover:bg-white/20" @click="scale = Math.min(4, scale + 0.25)" aria-label="Zoom in"><x-icon name="zoom-in" /></button>
            <button type="button" class="flex size-11 items-center justify-center rounded-xl bg-white/10 hover:bg-white/20" @click="rotate = (rotate + 90) % 360" aria-label="Rotate"><x-icon name="rotate" /></button>
            <button type="button" class="btn bg-pink text-white hover:bg-pink-dark" @click="zoom = null">Close</button>
        </div>
        <div class="flex flex-1 items-center justify-center overflow-auto p-4" @click.self="zoom = null">
            <img :src="zoom" alt="Document zoom" class="max-h-full max-w-full transition-transform" :style="`transform: rotate(${rotate}deg) scale(${scale})`">
        </div>
    </div>

    {{-- Confirmation --}}
    <x-admin.modal show="confirmOpen" :title="match($confirming) { 'approve' => 'Approve this driver?', 'resubmit' => 'Ask the driver to re-upload?', 'reject' => 'Reject this application?', default => 'Confirm' }">
        <p class="text-sm text-ink-soft">
            @switch($confirming)
                @case('approve') {{ $d->displayName() }} will be able to go online and receive bookings. They will get an SMS and a push notification. @break
                @case('resubmit') The driver will be told which photos to re-upload ({{ $rejectedCount }} rejected). @break
                @case('reject') The driver will be told the reason by SMS. @break
            @endswitch
        </p>
        @if (in_array($confirming, ['resubmit', 'reject']))
            <label for="action-reason" class="mt-4 block text-sm font-medium">{{ $confirming === 'reject' ? 'Reason (required)' : 'Note to the driver (optional)' }}</label>
            <textarea id="action-reason" wire:model="actionReason" rows="3" class="field mt-1.5"></textarea>
        @endif
        @error('action') <p class="mt-2 text-sm text-red-700" role="alert">{{ $message }}</p> @enderror
        <div class="mt-5 flex justify-end gap-2">
            <x-admin.button variant="ghost" wire:click="$set('confirmOpen', false)">Cancel</x-admin.button>
            <x-admin.button :variant="$confirming === 'reject' ? 'danger' : 'success'" wire:click="confirm" wire:loading.attr="disabled" data-confirm>{{ match($confirming) { 'approve' => 'Approve driver', 'resubmit' => 'Ask to resubmit', 'reject' => 'Reject application', default => 'Continue' } }}</x-admin.button>
        </div>
    </x-admin.modal>
</div>
