@php $photo = $driver->photo_path ? \Illuminate\Support\Facades\Storage::disk('public')->url($driver->photo_path) : null; @endphp
<div class="flex items-center gap-3">
    @if ($photo)
        <img src="{{ $photo }}" alt="" class="size-14 rounded-full object-cover ring-2 ring-white">
    @else
        <div class="flex size-14 items-center justify-center rounded-full bg-navy text-lg font-bold text-white">{{ mb_substr($driver->displayName(), 0, 1) }}</div>
    @endif
    <div class="min-w-0">
        <p class="truncate font-semibold">{{ $driver->displayName() }}</p>
        <p class="text-sm text-slate-brand">{{ $driver->vehicle_type?->label() }} · {{ $driver->vehicleNumber() ?? '—' }}</p>
    </div>
</div>
<dl class="mt-4 space-y-2 text-sm">
    <div class="flex justify-between gap-2"><dt class="text-slate-brand">Phone</dt><dd><a class="font-medium text-pink" href="tel:{{ $driver->user?->phone }}">{{ \App\Support\PhoneNumber::display($driver->user?->phone) }}</a></dd></div>
    <div class="flex justify-between gap-2"><dt class="text-slate-brand">Barangay</dt><dd>{{ $driver->barangay?->name ?? '—' }}</dd></div>
    <div class="flex justify-between gap-2"><dt class="text-slate-brand">Rating</dt><dd>{{ number_format($driver->rating_avg, 2) }} ({{ $driver->rating_count }})</dd></div>
    <div class="flex justify-between gap-2"><dt class="text-slate-brand">License expiry</dt><dd>{{ $driver->license_expires_at?->format('M j, Y') }}</dd></div>
</dl>
@if ($ride)
    <div class="mt-4 rounded-xl bg-pink/5 p-3 text-sm">
        <p class="font-semibold text-pink">Current ride {{ $ride->code }}</p>
        <p class="mt-1">{{ $ride->status->label() }} · {{ $ride->passenger_count }} pax</p>
        <p class="mt-1 text-slate-brand">Passenger: {{ $ride->guest?->name }} · {{ \App\Support\PhoneNumber::display($ride->guest?->phone) }}</p>
        <p class="mt-1 text-slate-brand">Pickup: {{ $ride->pickup_details ?: $ride->pickup_address }}</p>
        <a href="{{ route('admin.rides.show', $ride) }}" class="mt-2 inline-block font-medium text-pink hover:underline">Open ride</a>
    </div>
@endif
<div class="mt-4 flex gap-2 text-sm">
    <a href="{{ route('admin.drivers.show', $driver) }}" class="font-medium text-pink hover:underline">Driver profile</a>
    <span class="text-slate-300">·</span>
    <a href="{{ route('admin.history', ['driver' => $driver->id, 'date' => today()->toDateString()]) }}" class="font-medium text-pink hover:underline">Today's history</a>
</div>
