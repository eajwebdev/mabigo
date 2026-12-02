<div class="flex items-center gap-3">
    <x-admin.avatar :name="$driver->displayName()" :photo="$driver->photo_path" class="size-14" />
    <div class="min-w-0">
        <p class="font-semibold">{{ $driver->vehicleNumber() ?? 'No plate' }}</p>
        <p class="text-sm text-ink-soft">{{ $driver->vehicle_type?->label() }}</p>
    </div>
</div>
<dl class="mt-4 divide-y divide-line text-sm">
    <div class="flex justify-between gap-3 py-2"><dt class="text-ink-soft">Phone</dt><dd><a class="link" href="tel:{{ $driver->user?->phone }}">{{ \App\Support\PhoneNumber::display($driver->user?->phone) }}</a></dd></div>
    <div class="flex justify-between gap-3 py-2"><dt class="text-ink-soft">Barangay</dt><dd class="font-medium">{{ $driver->barangay?->name ?? '—' }}</dd></div>
    <div class="flex justify-between gap-3 py-2"><dt class="text-ink-soft">Rating</dt><dd class="font-medium">{{ $driver->rating_count ? number_format($driver->rating_avg, 2)." (".$driver->rating_count.")" : "No ratings yet" }}</dd></div>
    <div class="flex justify-between gap-3 py-2"><dt class="text-ink-soft">License expiry</dt><dd class="font-medium">{{ $driver->license_expires_at?->format('M j, Y') }}</dd></div>
</dl>
@if ($ride)
    <div class="mt-3 rounded-xl bg-pink/5 p-3 text-sm">
        <p class="font-semibold text-pink-dark">Current ride {{ $ride->code }}</p>
        <p class="mt-1">{{ $ride->status->label() }}, {{ $ride->passenger_count }} {{ \Illuminate\Support\Str::plural('passenger', $ride->passenger_count) }}</p>
        <p class="mt-1 text-ink-soft">Passenger: {{ $ride->guest?->name }}, {{ \App\Support\PhoneNumber::display($ride->guest?->phone) }}</p>
        <p class="mt-1 text-ink-soft">Pickup: {{ $ride->pickup_details ?: $ride->pickup_address }}</p>
        <a href="{{ route('admin.rides.show', $ride) }}" class="link mt-2 inline-flex min-h-9 items-center">Open ride</a>
    </div>
@endif
<div class="mt-4 grid grid-cols-2 gap-2">
    <a href="{{ route('admin.drivers.show', $driver) }}" class="btn btn-ghost">Profile</a>
    <a href="{{ route('admin.history', ['driver' => $driver->id, 'date' => today()->toDateString()]) }}" class="btn btn-ghost">Today's route</a>
</div>
