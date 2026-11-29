<?php

namespace App\Http\Controllers;

use App\Enums\VehicleType;
use App\Models\FareMatrix;
use App\Support\AppDownloads;
use App\Support\Settings;
use Illuminate\Http\RedirectResponse;
use Illuminate\View\View;
use Symfony\Component\HttpFoundation\StreamedResponse;

class LandingController extends Controller
{
    public function show(): View
    {
        $hotline = Settings::string('lgu_hotline');

        return view('landing', [
            'downloads' => collect(AppDownloads::APPS)->map(fn ($app, $key) => AppDownloads::current($key)),
            'fares' => $this->officialFares(),
            'hotline' => in_array($hotline, ['', 'TODO'], true) ? null : $hotline,
            'maxPassengers' => collect(VehicleType::cases())->mapWithKeys(fn ($type) => [$type->value => Settings::maxPassengers($type)]),
        ]);
    }

    public function download(string $app): StreamedResponse|RedirectResponse
    {
        $meta = AppDownloads::current($app);
        if ($meta === null) {
            return redirect()->to(route('home').'#download');
        }

        return AppDownloads::disk()->download($meta['path'], $meta['filename'], [
            'Content-Type' => 'application/vnd.android.package-archive',
            'X-Content-Type-Options' => 'nosniff',
            'Cache-Control' => 'no-cache',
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
