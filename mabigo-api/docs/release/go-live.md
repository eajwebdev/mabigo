# MabiGo go-live checklist

For EAJ and the LGU of Mabinay. Do not announce MabiGo to the public until every box is checked.

## 1. From the LGU

- [ ] Official barangay list with center coordinates
- [ ] Approved fares and the ordinance number (habal-habal and pedicab)
- [ ] 24/7 hotline number that answers SOS alerts, and who is on duty
- [ ] Data Protection Officer, and approval of `/privacy` and `/terms` (RA 10173)
- [ ] Office and staff who approve drivers; admin accounts created
- [ ] Binisaya text reviewed by a native speaker
- [ ] Signed MOA (`docs/handover/moa-checklist.md`), including who pays hosting and SMS

## 2. Accounts (owner fills in the keys on the server, never in chat or git)

- [ ] Domain, VPS, and a TLS certificate trusted by Android 6
- [ ] SMS gateway with registered sender name
- [ ] Firebase project (service account on the server, `google-services.json` in both apps)
- [ ] Google Maps key for the admin web map (optional, admin domain only). The Android apps use MapLibre and need no key
- [ ] Optional: Google sign-in (`GOOGLE_CLIENT_ID`), see `docs/google-sign-in.md`
- [ ] Release keystore created and backed up in two places

## 3. Server

Follow `deploy/README.md`, then:

```bash
php artisan mabigo:preflight        # must end without FAIL
```

- [ ] Preflight has no FAIL
- [ ] Uptime monitor on `/api/v1/health/deep` alerts a person
- [ ] Backup runs nightly and one restore was tested

## 4. Build and publish the apps

In `mabigo-android/local.properties` set `MABIGO_RELEASE_API_BASE_URL`, `REVERB_RELEASE_HOST`
and `REVERB_RELEASE_APP_KEY`; create `keystore.properties`; raise `versionCode` and `versionName` in both apps.

```bash
./gradlew testDebugUnitTest :app-passenger:assembleRelease :app-driver:assembleRelease
# on the server:
php artisan mabigo:publish-apk passenger app-passenger-release.apk 1.0.0
php artisan mabigo:publish-apk driver    app-driver-release.apk    1.0.0
```

The command refuses debug-signed, unsigned, wrong-app and placeholder-server builds. The landing page shows the
download buttons as soon as it succeeds. Always sign updates with the same keystore.

## 5. Real phones (cannot be tested on a PC)

- [ ] Install both apps from the landing page on Android 6, 8, 11 and 14 or newer
- [ ] SMS code arrives on Globe, Smart and DITO
- [ ] Full ride: book, accept, arrive, trip, complete, rate
- [ ] Driver stays tracked for 30 minutes with the screen off (Xiaomi, Oppo, Vivo and Samsung)
- [ ] Booking offer rings when the driver app is in the background
- [ ] SOS reaches the LGU panel and hotline staff; shared trip link opens
- [ ] Mobile data turned off for 2 minutes during a trip, then on: the route is complete
- [ ] Two-week pilot with 10 to 20 drivers (`docs/pilot/README.md`)