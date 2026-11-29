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
@endphp
<div x-data="{ zoom: null, rotate: 0, scale: 1 }">
    <x-admin.page-header :title="$d->displayName()" :subtitle="$d->status->label().' · '.($d->vehicle_type?->label() ?? 'no vehicle').' · submitted '.($d->submitted_at?->diffForHumans() ?? '—')">
        <a href="{{ route('admin.approvals') }}" wire:navigate class="text-sm font-medium text-slate-brand hover:text-navy">← Back to queue</a>
    </x-admin.page-header>

    @error('action')
        <div class="mb-4 rounded-lg border border-red-200 bg-red-50 px-4 py-3 text-sm text-red-800" role="alert">{{ $message }}</div>
    @enderror

    <div class="grid gap-6 xl:grid-cols-3">
        {{-- Documents side by side --}}
        <div class="grid gap-4 md:grid-cols-2 xl:col-span-2">
            @foreach ($types as $type)
                @php $doc = $documents->get($type->value); @endphp
                <section class="flex flex-col overflow-hidden rounded-2xl border bg-white shadow-sm {{ $doc?->status->value === 'accepted' ? 'border-green-300' : ($doc?->status->value === 'rejected' ? 'border-red-300' : 'border-slate-200') }}" data-doc="{{ $type->value }}">
                    <header class="flex items-center justify-between px-4 py-2.5">
                        <h3 class="font-semibold">{{ $type->label() }}</h3>
                        @if ($doc) <x-admin.badge :status="$doc->status" /> @else <span class="text-xs font-semibold text-red-600">Missing</span> @endif
                    </header>
                    @if ($doc)
                        @php $url = $doc->signedUrl(30); @endphp
                        <button type="button" class="block bg-slate-100" @click="zoom = @js($url); rotate = 0; scale = 1" aria-label="Zoom {{ $type->label() }}">
                            <img src="{{ $url }}" alt="{{ $type->label() }} photo" class="h-56 w-full object-contain" loading="lazy">
                        </button>
                    @else
                        <div class="flex h-56 items-center justify-center bg-slate-50 text-sm text-slate-brand">Not uploaded yet</div>
                    @endif
                    <dl class="grid grid-cols-2 gap-x-3 gap-y-1 px-4 py-3 text-sm">
                        @foreach ($facts($type) as $label => $value)
                            <dt class="text-slate-brand">{{ $label }}</dt><dd class="font-medium">{{ $value ?: '—' }}</dd>
                        @endforeach
                    </dl>
                    @if ($doc)
                        <div class="mt-auto space-y-2 border-t border-slate-100 px-4 py-3">
                            @if ($doc->status->value === 'rejected')
                                <p class="text-sm text-red-700">Rejected: {{ $doc->reject_reason }}</p>
                            @endif
                            <div class="flex flex-wrap gap-1.5">
                                @foreach (\App\Livewire\Admin\Approvals\Review::QUICK_REASONS as $reason)
                                    <button type="button" wire:click="quickReason('{{ $type->value }}', @js($reason))" class="rounded-full bg-slate-100 px-2.5 py-1 text-xs hover:bg-slate-200">{{ $reason }}</button>
                                @endforeach
                            </div>
                            <div class="flex gap-2">
                                <input type="text" wire:model="rejectReasons.{{ $type->value }}" placeholder="Reason if rejecting" class="min-w-0 flex-1 rounded-lg border-slate-300 text-sm focus:border-pink focus:ring-pink" aria-label="Reject reason for {{ $type->label() }}">
                                <x-admin.button variant="ghost" wire:click="rejectDocument('{{ $type->value }}')" class="text-red-700">Reject</x-admin.button>
                                <x-admin.button variant="success" wire:click="acceptDocument('{{ $type->value }}')">Accept</x-admin.button>
                            </div>
                            @error('reject.'.$type->value) <p class="text-xs text-red-600">{{ $message }}</p> @enderror
                        </div>
                    @endif
                </section>
            @endforeach
        </div>

        {{-- Driver details + decision --}}
        <div class="space-y-6">
            <x-admin.card title="Details">
                <dl class="space-y-2 text-sm">
                    @foreach ([
                        'Mobile' => \App\Support\PhoneNumber::display($d->user?->phone),
                        'Birthdate' => $d->birthdate?->format('M j, Y').($d->birthdate ? ' ('.$d->birthdate->age.')' : ''),
                        'Barangay' => $d->barangay?->name,
                        'Address' => $d->address,
                        'Emergency contact' => trim(($d->emergency_contact_name ?? '').' '.\App\Support\PhoneNumber::display($d->emergency_contact_phone)),
                        'Tracking consent' => $d->consent_tracking_at?->format('M j, Y g:i A'),
                        'Privacy consent' => $d->consent_privacy_at?->format('M j, Y g:i A'),
                    ] as $label => $value)
                        <div class="flex justify-between gap-3"><dt class="text-slate-brand">{{ $label }}</dt><dd class="text-right font-medium">{{ $value ?: '—' }}</dd></div>
                    @endforeach
                </dl>
            </x-admin.card>

            <x-admin.card title="Decision">
                @if ($blockers)
                    <div class="mb-4 rounded-lg bg-amber-50 p-3 text-sm text-amber-900" data-approve-blockers>
                        <p class="font-semibold">Approve is disabled:</p>
                        <ul class="mt-1 list-disc pl-5">@foreach ($blockers as $b)<li>{{ $b }}</li>@endforeach</ul>
                    </div>
                @endif
                <div class="flex flex-col gap-2">
                    <x-admin.button variant="success" wire:click="openConfirm('approve')" :disabled="(bool) $blockers" data-approve>Approve driver</x-admin.button>
                    <x-admin.button variant="ghost" wire:click="openConfirm('resubmit')" :disabled="$rejectedCount === 0" title="Reject at least one document first">Ask to resubmit</x-admin.button>
                    <x-admin.button variant="danger" wire:click="openConfirm('reject')">Reject application</x-admin.button>
                </div>
            </x-admin.card>

            <x-admin.card title="Status history" :padding="false">
                <ol class="divide-y divide-slate-100 text-sm">
                    @forelse ($d->statusLogs as $log)
                        <li class="px-5 py-2.5">
                            <p><span class="font-medium">{{ ucfirst($log->to_status) }}</span> <span class="text-slate-brand">· {{ $log->created_at?->format('M j, g:i A') }} · {{ $log->changer?->name ?? 'system/driver' }}</span></p>
                            @if ($log->reason)<p class="text-slate-brand">{{ $log->reason }}</p>@endif
                        </li>
                    @empty
                        <li class="px-5 py-3 text-slate-brand">No history.</li>
                    @endforelse
                </ol>
            </x-admin.card>
        </div>
    </div>

    {{-- Zoom / rotate viewer --}}
    <div x-show="zoom" x-cloak class="fixed inset-0 z-50 flex flex-col bg-navy/95" @keydown.escape.window="zoom = null">
        <div class="flex items-center justify-end gap-2 p-3 text-white">
            <button type="button" class="rounded-lg bg-white/10 px-3 py-2" @click="scale = Math.max(0.5, scale - 0.25)">−</button>
            <button type="button" class="rounded-lg bg-white/10 px-3 py-2" @click="scale = Math.min(4, scale + 0.25)">+</button>
            <button type="button" class="rounded-lg bg-white/10 px-3 py-2" @click="rotate = (rotate + 90) % 360">Rotate</button>
            <button type="button" class="rounded-lg bg-pink px-3 py-2 font-semibold" @click="zoom = null">Close</button>
        </div>
        <div class="flex flex-1 items-center justify-center overflow-auto p-4" @click.self="zoom = null">
            <img :src="zoom" alt="Document zoom" class="max-h-full max-w-full transition-transform" :style="`transform: rotate(${rotate}deg) scale(${scale})`">
        </div>
    </div>

    {{-- Confirmation --}}
    <x-admin.modal show="confirmOpen" :title="match($confirming) { 'approve' => 'Approve this driver?', 'resubmit' => 'Ask the driver to re-upload?', 'reject' => 'Reject this application?', default => 'Confirm' }">
        <p class="text-sm text-slate-brand">
            @switch($confirming)
                @case('approve') {{ $d->displayName() }} will be able to go online and receive bookings. They will get an SMS and a push notification. @break
                @case('resubmit') The driver will be told which photos to re-upload ({{ $rejectedCount }} rejected). @break
                @case('reject') The driver will be told the reason by SMS. @break
            @endswitch
        </p>
        @if (in_array($confirming, ['resubmit', 'reject']))
            <textarea wire:model="actionReason" rows="3" class="mt-3 w-full rounded-lg border-slate-300 text-sm focus:border-pink focus:ring-pink" placeholder="{{ $confirming === 'reject' ? 'Reason (required)' : 'Note to the driver (optional)' }}"></textarea>
        @endif
        @error('action') <p class="mt-2 text-sm text-red-600">{{ $message }}</p> @enderror
        <div class="mt-4 flex justify-end gap-2">
            <x-admin.button variant="ghost" wire:click="$set('confirmOpen', false)">Cancel</x-admin.button>
            <x-admin.button :variant="$confirming === 'reject' ? 'danger' : 'success'" wire:click="confirm" data-confirm>Yes, continue</x-admin.button>
        </div>
    </x-admin.modal>
</div>
