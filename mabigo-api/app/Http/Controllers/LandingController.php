<?php

namespace App\Http\Controllers;

use App\Enums\VehicleType;
use App\Models\AppRelease;
use App\Models\FareMatrix;
use App\Support\AppDownloads;
use App\Support\LguSetup;
use App\Support\Settings;
use Illuminate\Http\RedirectResponse;
use Illuminate\View\View;
use Symfony\Component\HttpFoundation\StreamedResponse;

class LandingController extends Controller
{
    public function show(): View
    {
        // The public page must open even if the database is briefly unreachable:
        // then it shows the defaults and "Not yet available" instead of an error page.
        $data = rescue(fn () => [
            'downloads' => collect(AppDownloads::APPS)->map(fn ($app, $key) => AppDownloads::current($key)),
            'fares' => $this->officialFares(),
            'hotline' => LguSetup::isReal($h = Settings::string('lgu_hotline')) ? $h : null,
            'emergency' => Settings::string('emergency_number') ?: '911',
            'retentionDays' => Settings::int('ride_locations_retention_days'),
            'maxPassengers' => collect(VehicleType::cases())->mapWithKeys(fn ($type) => [$type->value => Settings::maxPassengers($type)]),
        ], fn () => [
            'downloads' => collect(AppDownloads::APPS)->map(fn () => null),
            'fares' => [],
            'hotline' => null,
            'emergency' => '911',
            'retentionDays' => (int) config('mabigo.retention_days.ride_locations'),
            'maxPassengers' => collect(config('mabigo.max_passengers')),
        ]);

        return view('landing', $data + ['minAndroid' => (string) config('mabigo.min_android')]);
    }

    public function download(string $app): StreamedResponse|RedirectResponse
    {
        $meta = AppDownloads::current($app);
        if ($meta === null) {
            return redirect()->to(route('home').'#download');
        }

        AppRelease::query()->whereKey($meta['id'])->increment('download_count');

        return AppDownloads::disk()->download($meta['path'], $meta['filename'], [
            'Content-Type' => 'application/vnd.android.package-archive',
            'X-Content-Type-Options' => 'nosniff',
            // Always the newest file: no phone or proxy may keep an older copy.
            'Cache-Control' => 'no-store, max-age=0',
        ]);
    }

    /** Only fares with a real ordinance number are shown to the public, never the placeholders. */
    private function officialFares(): array
    {
        return collect(VehicleType::cases())
            ->map(fn ($type) => FareMatrix::current($type))
            ->filter(fn ($row) => $row && ! in_array($row->ordinance_no, [null, '', 'TODO'], true))
            ->values()->all();
    }
}
