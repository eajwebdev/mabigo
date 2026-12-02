# MabiGo Android

Two apps and shared core modules for **MabiGo**, the habal-habal and pedicab booking system of the
Municipality of Mabinay, Negros Oriental: a project of the LGU, an initiative of the Municipal Mayor.
Developed by **EAJ Web Development Services** (https://www.facebook.com/eajwebdev).

| Module | What it is |
| --- | --- |
| `app-passenger` | **MabiGo**, `ph.mabinay.mabigo` (no account, guest session) |
| `app-driver` | **MabiGo Driver**, `ph.mabinay.mabigo.driver` (registration + admin approval) |
| `core/model` | Pure Kotlin models (`GeoPoint`, `RideStatus`, `MabiGoEnvironment`, ...) |
| `core/network` | Retrofit + OkHttp + kotlinx.serialization, `ApiError`, `ApiResult`, `NetworkMonitor` |
| `core/realtime` | Laravel Reverb (Pusher protocol) client, `Flow<RealtimeEvent>`, reconnect with backoff |
| `core/location` | Fused location Flows, permission helpers (API 23 to 36), GPS-off dialog |
| `core/map` | `MabiGoMap` (MapLibre Native), gliding driver markers |
| `core/database` | Room: `queued_locations`, `barangays`, `places` |
| `core/datastore` | DataStore: token, guest profile, settings |
| `core/ui` | Shared UI glue: `UiText` + API error texts, screen header, blocked notice, dial/share, Coil `PersonAvatar` |
| `core/designsystem` | Theme (Poppins, brand colours), components, logos, `PoweredByEAJ()`, `EajAboutCard()` |
| `baselineprofile` | Startup Baseline Profile generator for `app-passenger` |
| `build-logic` | Gradle convention plugins (`mabigo.android.application`, `...library`, `...hilt`, ...) |

minSdk **23** (Android 6.0), targetSdk **36** (Google Play requirement since Aug 2026), compileSdk 37.1,
Java 17, R8 for release, Lint `NewApi` = error.

### Version pins for Android 6 (read before upgrading)

`gradle/libs.versions.toml` uses the latest stable versions **that still support minSdk 23**.
These newer releases require minSdk 24 and are deliberately not used:
Compose BOM 2026.11.01 (Compose 1.13 / Material3 1.5), Navigation 2.10, DataStore 1.3,
Firebase BoM 35 and googleid 1.2 (pinned to 1.1.1). MapLibre uses the OpenGL artifact
(`android-sdk-opengl`), because the default one needs Vulkan (Android 7+). The manifest merger fails
the build if any dependency needs minSdk > 23, so an accidental bump is caught immediately.

## Requirements

- Android Studio with Android Gradle Plugin **9.5** support (the project uses AGP 9.5.3, Gradle 9.9.3,
  Kotlin 2.4.21). Older Studio versions refuse to sync: update Studio, or build from the command line.
- JDK 17+ (Android Studio's bundled JBR 21 works).
- Android SDK platform 36.

## 1. `local.properties` (never committed)

Copy `local.properties.example` to `local.properties` and fill in what you need. Every key has a
safe default in `local.defaults.properties`, so the app builds with no keys at all.

| Key | Used for | Default |
| --- | --- | --- |
| `MABIGO_API_BASE_URL` | Debug API URL | `http://10.0.2.2:8000/api/v1/` |
| `REVERB_HOST` | Debug Reverb host | `10.0.2.2` |
| `REVERB_PORT` | Debug Reverb port | `8080` |
| `REVERB_USE_TLS` | Debug Reverb TLS | `false` |
| `REVERB_APP_KEY` | Reverb app key (copy from `mabigo-api/.env`) | empty (realtime disabled) |
| `MABIGO_RELEASE_API_BASE_URL` | Release API URL | `https://api.mabigo.example/api/v1/` (placeholder) |
| `REVERB_RELEASE_HOST` | Release Reverb host (wss on 443) | `ws.mabigo.example` (placeholder) |
| `REVERB_RELEASE_APP_KEY` | Release Reverb key | empty |

Put comments on their own line: in `.properties` files `KEY=value # note` makes `# note` part of the value.

**Map:** MapLibre Native with OpenStreetMap data from [OpenFreeMap](https://openfreemap.org): no key and no billing.
To use another style or your own tile server, change `map_style_url` in `core/map/src/main/res/values/strings.xml`.

**Sign in with Google** (optional): no Android setting, see `mabigo-api/docs/google-sign-in.md`.

## 2. Firebase (push notifications): optional for now

There is no `google-services.json` yet, and both apps build and run without it.
When the Firebase project exists:

1. Add two Android apps in the Firebase console: `ph.mabinay.mabigo` and `ph.mabinay.mabigo.driver`.
2. Download each `google-services.json` and put it in **`app-passenger/google-services.json`** and
   **`app-driver/google-services.json`** (git-ignored).
3. Rebuild. The Google Services plugin is applied automatically when the file exists, and
   `PushSupport.isConfigured()` (which checks `FirebaseApp.getApps(context)`) turns true.

## 3. Run against the local Laravel API

In `mabigo-api/`:

```bash
php artisan serve --host=0.0.0.0 --port=8000   # API
php artisan reverb:start                       # realtime (port 8080)
```

From the **emulator**, the host machine is `10.0.2.2` (already the default). From a **real phone** on
the same Wi-Fi, set `MABIGO_API_BASE_URL=http://<PC LAN IP>:8000/api/v1/` and `REVERB_HOST=<PC LAN IP>`.
Debug builds allow plain `http://` (see `src/debug/res/xml/network_security_config.xml`); release builds are HTTPS only.

Then run `app-passenger` or `app-driver`, or from the command line:

```bash
./gradlew :app-passenger:installDebug :app-driver:installDebug
```

### Debug tools (debug builds only)

In debug builds the **About** screen shows **Map preview** (user location, draggable pickup pin, drop-off, route, and an
animated test driver) and **Realtime test** (connect to Reverb, subscribe to the public
`mabigo-smoke-test` channel, ping `/health`). To send a test event:

```bash
php artisan tinker --execute "Illuminate\Support\Facades\Broadcast::connection('reverb')->broadcast(['mabigo-smoke-test'], 'ping', ['ok' => true]);"
```

The smoke-test channel is public and debug-only: real app data (locations, rides) only goes on
private channels (`private-driver.{id}`, `private-ride.{id}`, `private-admin`).

## 4. Build, test, lint

Unit tests run on the JVM (no emulator needed). Robolectric tests launch both apps (splash, home,
EAJ footer intent) and render screenshots to `<module>/build/outputs/roborazzi/`.
`core/realtime`'s `RealtimeSmokeTest` is an opt-in live test against local Reverb + API; it runs only
when `MABIGO_REVERB_KEY` is set (`MABIGO_PHP` + `MABIGO_API_DIR` let it broadcast the ping itself):

```powershell
$env:MABIGO_REVERB_KEY='<REVERB_APP_KEY from mabigo-api/.env>'; $env:MABIGO_PHP='C:\php84\php.exe'
$env:MABIGO_API_DIR='..\mabigo-api'; ./gradlew :core:realtime:testDebugUnitTest
```

### Live passenger end-to-end test (opt-in)

`app-passenger`'s `LivePassengerFlowTest` runs the real passenger code against the local API:
guest session, booking, driver accept (plain HTTP as an approved simulated driver), then checks that
the ride screen switches to tracking from the Reverb `RideStatusChanged` event, follows the driver,
and rates the completed trip. Prepare a driver token (`php artisan mabigo:simulate-drivers --ticks=1 --count=1`,
then `$user->createToken('android-e2e', ['driver'])` for `+639000000001`), then:

```powershell
$env:MABIGO_E2E_API='http://127.0.0.1:8000/api/v1/'; $env:MABIGO_REVERB_KEY='<REVERB_APP_KEY>'
$env:MABIGO_DRIVER_TOKEN='<driver token>'; $env:MABIGO_DRIVER_LAT='9.73'; $env:MABIGO_DRIVER_LNG='122.93'
./gradlew :app-passenger:testDebugUnitTest --tests '*LivePassengerFlowTest'
```

Test guests use `+63999xxxxxxx` numbers: delete them (and their rides) from the dev DB afterwards.


```bash
./gradlew testDebugUnitTest :core:model:test     # unit tests
./gradlew :app-passenger:assembleDebug :app-driver:assembleDebug
./gradlew :app-passenger:assembleRelease :app-driver:assembleRelease   # R8; release key if keystore.properties exists, else debug key
./gradlew :app-passenger:lintDebug :app-driver:lintDebug               # NewApi is an error
./gradlew :app-passenger:generateBaselineProfile                       # needs a device/emulator API 28+
```

**Release signing:** copy `keystore.properties.example` to `keystore.properties` and follow the comments in it.
Both files it needs (`keystore.properties`, `*.jks`) are git-ignored. Without it the release build is signed
with the debug key and only works locally: `mabigo:publish-apk` on the server refuses it. Full steps:
`mabigo-api/docs/release/go-live.md`.

## 5. Passenger app (prompt 07)

Welcome (name + number once, OTP only when the API answers `OTP_REQUIRED`) -> Home/Book (map + sheet,
GPS pickup pin, drop-off search over cached places/barangays or a map pin, vehicle, passenger stepper
limited by `GET /config`, note, nearby drivers, fare range) -> ride screen (searching radar, driver card
with LGU Verified, live marker, ETA, call / share / SOS / cancel, on trip, completed with cash fare and
rating). History, Profile (edit, clear data) and About. The active ride is restored on launch
(`GET /rides/active`). Ride updates come over `private-ride.{id}`; while the socket is down the app polls
`GET /rides/{id}` every 5 s and shows "Last updated X s ago" when the driver position is stale.
FCM ride notifications work once `app-passenger/google-services.json` exists.

## 6. Driver app (prompt 08)

SMS OTP login (SMS User Consent API fills the code; the API's `debug_code` is shown only in debug
builds) -> 6-step registration wizard saved on the server after every step (resumable) -> photos
(camera or gallery, guide frame, preview/retake, compressed to 1600 px JPEG 80, upload with progress
and retry) -> Waiting for approval (timeline, reject reasons, "Re-upload" jumps to that photo, pull to
refresh, refresh on `DriverStatusChanged`). Home is reachable only when approved (`ApprovalGate`).

Going online: precise location -> notifications (13+) -> GPS dialog -> `POST /driver/online` -> starts
`DriverLocationService` (foreground, type location, "MabiGo: You're online, location shared with the
LGU" + Go Offline). Points go to Room `queued_locations` first; `LocationSender` posts batches (max 100,
oldest first) every 5 s on a trip / 15 s idle with exponential backoff, and the API's `tracking` block
switches GPS between 15 s/25 m and 4 s/10 m. `NOT_APPROVED` / `SUSPENDED` / `LICENSE_EXPIRED` stop
tracking and show the matching screen. WorkManager flushes leftovers when the network returns or after
a reboot. Offers arrive on `private-driver.{id}` (or FCM) as a full-screen card with sound, vibration,
heads-up notification and a 20 s countdown. Background location is asked only on Android 10+ after
an explanation; a battery-optimisation guide is shown once.

`LiveDriverFlowTest` (opt-in) runs registration -> approval -> tracking -> offers (ALREADY_TAKEN for a
second driver) -> 2-minute offline queue -> document rejection -> license expiry against the local API.
It needs `MABIGO_E2E_API`, `MABIGO_REVERB_KEY`, `MABIGO_PHP`, `MABIGO_API_DIR` and `MABIGO_HELPER`
(a scratch PHP script that calls `DriverApprovalService`; not part of either repo).

## 7. Tracking reliability (prompt 09)

| What | Where |
| --- | --- |
| Connection chip "Live" / "Reconnecting…" / "Offline: last updated 40 s ago" | `core/ui/ConnectionChip.kt` (`ConnectionStatus.of(isLive, isOnline, lastUpdateAge)`): passenger ride screen, driver Home (online) and Trip |
| Fallback ladder Reverb -> polling -> FCM | `DefaultRideTracker`: socket while connected + subscribed; `GET /rides/{id}` every 5 s while not (stops again after the re-subscribe); while live it still refreshes after 10 s without socket events (the API skips broadcasts for 30 s after a Reverb failure) and every 30 s. FCM pushes call `RideRefreshSignals.ping(rideId)`. Socket reconnect backoff is capped at 15 s |
| Driver offers without the socket | `OfferFallbackPoller` in `DriverLocationService`: `GET /driver/offers/current` every 5 s while online + idle and the socket is down (and 35 s after it reconnects); the trip screen uses the same `RideTracker`, so passenger cancels arrive by polling too |
| Marker smoothing | `core/map/MarkerSmoothing.kt` + `AnimatedDriverMarker`: glide over the time between fixes (0.4-3 s), snap when a jump is > 500 m in < 5 s, ignore accuracy > 100 m |
| ETA "about N min" | `core/model/Eta.kt`: straight line x 1.4 / average speed of the last 60 s (min 15 km/h habal-habal, 8 km/h pedicab); the server's `eta_minutes` while fresh (< 15 s and no newer position), else computed locally |

`LiveTrackingFallbackTest` (opt-in, app-passenger) is the prompt 09 acceptance test: with the API
running and nothing on port 8080 it starts Reverb itself, books a ride for the simulated driver, kills
that Reverb process mid-trip, checks the passenger keeps moving by polling, restarts Reverb and checks
the tracker is live on the socket again. Env: `MABIGO_E2E_API`, `MABIGO_REVERB_KEY`, `MABIGO_PHP`,
`MABIGO_API_DIR`, `MABIGO_TRACKING_HELPER` (scratch PHP script: sim-driver token + cleanup).

## 8. Safety, polish, sounds, Binisaya (prompt 10)

| What | Where |
| --- | --- |
| SOS (both apps) | `core/ui/Sos.kt`: `SosHoldButton` (hold 2 s, progress ring; a tap only shows a hint; TalkBack double-tap-and-hold sends) and `SosScreen` (Sending… / Sent, "Call LGU hotline" from `GET /config` and "Call 911", ACTION_DIAL only). `core/network/SosSender.kt` posts `POST /rides/{id}/sos` with the current fix, else the last known one, else the driver position / pickup point, and keeps retrying while offline (in memory, app-wide scope; it does not survive the process being killed). Passenger: ride screen; driver: trip screen |
| Share trip | Passenger ride screen, only while accepted / arrived / on trip and when the API returned `share_url` (`/t/{token}`); not shown on the ended screens |
| Pickup verification | Passenger: 80 dp driver photo (Coil, decoded at that size) and the plate in large type; driver: passenger name in large type |
| States | Shared `OfflineBanner` / `AutoOfflineBanner`, `GpsOffBanner`, `ErrorState` (retry), `EmptyState`, loading on every screen; driver trip now also has no-internet, GPS-off and load-error + retry |
| Accessibility | `AccessibilityTest` (passenger) and `DriverAccessibilityTest` render the main screens at font scale 1.3 (`build/outputs/roborazzi/*_font130.png`) and fail on clipped text, touch targets under 48 dp and unlabelled controls |
| Binisaya | `values-ceb/strings.xml` in `core/ui`, `app-passenger`, `app-driver`: main screens only, marked "DRAFT - for review by a native speaker at the LGU before release"; the rest falls back to English (lint `MissingTranslation` is a warning). EAJ credit texts are not translated |
| Sounds | `res/raw/offer_ring.wav` and `res/raw/driver_found.wav`, synthesized (no samples, no copyright). Offer ring loops with vibration until Accept / Decline / closed / 20 s (`OfferRinger`); the chime plays once when a driver accepts. Both use the ringtone / notification streams, so silent and vibrate mode and Do Not Disturb are respected (no sound; vibration only in vibrate mode). The alarm stream is not used on purpose |
| Privacy + Terms | `LegalLinks` on both About screens (ACTION_VIEW). URLs from `GET /config` (`privacy_url`, `terms_url`), built from the API base URL (`/privacy`, `/terms`) until the config loads |

`LiveSosTest` (opt-in, app-passenger): passenger SOS (app code), driver SOS (same endpoint the
driver app uses) and one passenger SOS raised offline, measured on `private-admin` (what the admin
panel listens to) with a temporary admin; then it runs only that ride's queued `SendSms` jobs and
reads the log SMS driver. Env: `MABIGO_E2E_API`, `MABIGO_REVERB_KEY`, `MABIGO_PHP`, `MABIGO_API_DIR`,
`MABIGO_SOS_HELPER` (scratch PHP script; it sets a temporary LGU hotline and driver emergency
contact and restores both in cleanup).

## 9. Android 6 / older phones

Release builds: R8 full mode (`android.enableR8.fullMode=true`), resource shrinking, App Bundle
split by ABI and density (language split off so `values-ceb` is always installed), Coil with a
10% memory cache, a 20 MB disk cache and images decoded at display size. Baseline Profiles:
`app-*/src/main/baseline-prof.txt` (hand-written: startup + main screens) are compiled into every
release build; the generators in `:baselineprofile` (passenger) and `:baselineprofile-driver`
need a real phone (API 28+): `./gradlew :app-passenger:generateBaselineProfile` /
`:app-driver:generateBaselineProfile`. Release network config allows HTTPS only (no cleartext);
only debug builds allow http to the local API.

An `MabiGo_API23` AVD (Android 6.0, google_apis x86) can be created from
`system-images/android-23/google_apis/x86`. The Android emulator needs hardware acceleration on
Windows (enable **Windows Hypervisor Platform** or install the Android Emulator Hypervisor Driver).


- No API 24+ calls without version checks; Lint `NewApi` fails the build.
- Logo vectors with gradients live in `drawable-v24/`; `drawable/` has solid-colour fallbacks for API 23.
- Legacy PNG launcher icons for API 23 to 25; adaptive icons (navy passenger, pink driver with a
  DRIVER badge) from API 26; themed monochrome icon from API 33.
- Production TLS: use a certificate chain trusted by Android 6/7 (not Let's Encrypt only). See the project brief.

## 10. EAJ credit

`PoweredByEAJ()` (footer) and `EajAboutCard()` (About screen) are in
`core/designsystem/.../eaj/PoweredByEAJ.kt`. Tapping the EAJ logo or name always opens
https://www.facebook.com/eajwebdev (Facebook app if installed, else the browser). The branded splash
(`BrandedSplash()`) shows "Developed by EAJ Web Development Services" with the EAJ mark.

Poppins is bundled under the SIL Open Font License (`core/designsystem/POPPINS-OFL.txt`).
