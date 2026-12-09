<?php

namespace App\Http\Controllers\Admin;

use App\Enums\SosStatus;
use App\Http\Controllers\Controller;
use App\Models\AuditLog;
use App\Models\Driver;
use App\Models\SosAlert;
use App\Services\DriverHistoryService;
use App\Support\DriverLiveState;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;
use Symfony\Component\HttpFoundation\StreamedResponse;

/** JSON + CSV behind the admin Live Map and Driver History pages. */
class MapDataController extends Controller
{
    /** GET /admin/data/live/drivers: every online driver with a GPS fix. */
    public function liveDrivers(): JsonResponse
    {
        $drivers = Driver::query()
            ->where('is_online', true)
            ->whereNotNull('location_at')
            ->get()
            ->map(fn (Driver $d) => DriverLiveState::payload($d))
            ->values();

        return response()->json(['drivers' => $drivers, 'at' => now()->toIso8601String()]);
    }

    /**
     * GET /admin/data/sos/open: open SOS alerts, newest first. The SOS alarm polls this when the
     * socket is not connected (e.g. shared hosting without Reverb), so an alert still rings.
     */
    public function openSos(): JsonResponse
    {
        $alerts = SosAlert::query()
            ->where('status', SosStatus::Open)
            ->with(['ride', 'guest', 'driver'])
            ->latest('id')
            ->limit(20)
            ->get()
            ->map(fn (SosAlert $a) => [
                'sos_id' => $a->id,
                'raised_by' => $a->raised_by->value,
                'name' => $a->raised_by->value === 'driver' ? $a->driver?->displayName() : $a->guest?->name,
                'ride_code' => $a->ride?->code,
                'at' => $a->created_at?->toIso8601String(),
            ])
            ->values();

        return response()->json(['alerts' => $alerts]);
    }

    /** GET /admin/data/live/drivers/{driver}: side panel HTML. */
    public function liveDriver(Driver $driver): JsonResponse
    {
        $driver->load(['user', 'barangay']);
        $ride = $driver->activeRide()?->load('guest');

        return response()->json([
            'driver' => DriverLiveState::payload($driver),
            'html' => view('admin.partials.live-driver-panel', ['driver' => $driver, 'ride' => $ride])->render(),
        ]);
    }

    /** GET /admin/history/export?driver=&date= */
    public function exportHistory(Request $request, DriverHistoryService $history): StreamedResponse
    {
        $data = $request->validate([
            'driver' => ['required', 'integer', 'exists:drivers,id'],
            'date' => ['required', 'date'],
        ]);

        $driver = Driver::query()->findOrFail($data['driver']);
        $day = $history->forDay($driver, $data['date']);
        $codes = collect($day['trips'])->pluck('code', 'id');

        AuditLog::record('history.exported', $driver, ['date' => $data['date']]);

        $filename = sprintf('mabigo-driver-%d-%s.csv', $driver->id, $data['date']);

        return response()->streamDownload(function () use ($day, $codes) {
            $out = fopen('php://output', 'w');
            fputcsv($out, ['recorded_at', 'lat', 'lng', 'speed_mps', 'accuracy_m', 'ride_code', 'gap_before']);
            foreach ($day['points'] as $p) {
                fputcsv($out, [$p['t'], $p['lat'], $p['lng'], $p['speed'], $p['accuracy'], $p['ride_id'] ? $codes[$p['ride_id']] : '', $p['gap_before'] ? 'yes' : '']);
            }
            fclose($out);
        }, $filename, ['Content-Type' => 'text/csv']);
    }
}
