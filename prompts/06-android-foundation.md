# Prompt 06: Android foundation (Kotlin + Jetpack Compose)

**Tool:** **Android Studio** (not VS Code) + your AI coding agent, inside `mabigo-android/`.
**Before you start:** read `00-PROJECT-BRIEF.md` sections 4–8.

## Goal
One Android Studio project with two apps and shared core modules, the MabiGo design system, EAJ credit components, and working network + real-time plumbing.

## Tasks
1. Create the multi-module project:
   ```
   app-passenger  (ph.mabinay.mabigo)          "MabiGo"
   app-driver     (ph.mabinay.mabigo.driver)   "MabiGo Driver"
   core/model  core/network  core/realtime  core/location
   core/database  core/datastore  core/designsystem  core/map
   ```
   Use a Gradle version catalog (`gradle/libs.versions.toml`) with the **latest stable** versions; convention plugins in `build-logic/`.
2. `minSdk = 23`, `targetSdk` = current Play requirement, Java 17, R8 enabled for release, Baseline Profiles module.
3. **Design system** (`core/designsystem`):
   - Colors, typography (Poppins from `res/font`, Google Fonts is OFL), shapes from the brief.
   - Components: `MabiButton`, `MabiTextField`, `StatusChip`, `VerifiedBadge`, `EmptyState`, `ErrorState`, `NoInternetBanner`, `GpsOffBanner`, `LoadingOverlay`.
   - Copy `starter/android/PoweredByEAJ.kt` into the module. It contains `PoweredByEAJ()` (footer) and `EajAboutCard()`, both opening **https://www.facebook.com/eajwebdev** on tap.
   - Put `assets/eaj/eaj-mark-on-dark.png` and `eaj-mark-on-light.png` in `res/drawable-nodpi/` as `eaj_mark_on_dark.png` / `eaj_mark_on_light.png`.
   - Import the MabiGo logo SVGs (`assets/mabigo/svg/`) as Vector Drawables.
4. **App icons**: Image Asset → adaptive icon from `assets/mabigo/svg/mabigo-adaptive-foreground.svg` + background `#0A1235` for the passenger app. Driver app: same mark on a pink `#D81B60` background so drivers can tell the apps apart.
5. **Splash screen**: `androidx.core:core-splashscreen` (works back to Android 6), then a 1.2 s branded screen: MabiGo stacked logo + "Developed by EAJ Web Development Services" + EAJ mark.
6. **Network** (`core/network`): Retrofit + OkHttp + kotlinx.serialization, base URL from `BuildConfig`, auth interceptor adding the Sanctum token, error mapper reading the API `code` field into a sealed `ApiError`, 15 s timeouts, retry on idempotent GETs.
7. **Real time** (`core/realtime`): wrapper around `pusher-java-client` configured for Reverb (host, port 443, TLS, app key from BuildConfig), private channel auth via `/api/v1/broadcasting/auth` with the bearer token, exposes `Flow<RealtimeEvent>`, auto-reconnect with backoff, and a `connectionState` flow so features can fall back to polling.
8. **Location** (`core/location`): `FusedLocationProviderClient` wrapper with `currentLocation()` and `locationUpdates(intervalMs, minDistanceM)` as Flows; permission helpers that work on API 23–35; GPS-off detection with `SettingsClient` resolution dialog.
9. **Map** (`core/map`): `MabiGoMap` composable on `maps-compose` with: user dot, draggable pickup pin, drop-off pin, route polyline, and `AnimatedDriverMarker` that **interpolates position over ~1 s and rotates to bearing**. Map style JSON with muted colors so pink/navy markers stand out.
10. **Storage**: Room DB (`queued_locations`, cached `barangays`, `places`), DataStore (token, guest profile, settings).
11. **Older phones** (see brief): `NotificationCompat` + channels only on API 26+, legacy PNG launcher icons, no API-26+ calls without version checks. Add Lint `NewApi` as an error.
12. Hilt everywhere; one `ViewModel` per screen exposing `StateFlow<UiState>`; stateless composables with `@Preview`s.
13. Secrets: Maps API key and Reverb key in `local.properties` via the Secrets Gradle Plugin; never committed.

## Acceptance checklist
- [ ] Both apps build and launch on an **Android 6.0 emulator** and on Android 14+
- [ ] Splash shows MabiGo + EAJ; tapping the EAJ footer opens the Facebook page (Facebook app if installed, else browser)
- [ ] `MabiGoMap` preview screen shows the user location and an animated test marker
- [ ] Realtime test screen connects to the local Reverb server and receives a test event

## Commit
`feat(android): multi-module setup, design system, eaj credit, map, realtime core` → tag `v0.6-android-core`
