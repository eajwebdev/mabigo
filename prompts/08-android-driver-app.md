# Prompt 08: Driver app (license registration, admin approval, always tracked online)

**Before you start:** read `00-PROJECT-BRIEF.md` sections 3.2 and 3.3.

## Goal
Only legit, admin-approved drivers with a valid driver's license can go online. While online they are tracked continuously and receive bookings.

## Screens
1. **Login**: mobile number → SMS OTP (6 digits, auto-read with SMS User Consent API where available).
2. **Registration wizard** (resumable; progress saved on the server after every step):
   1. Personal: full name, birthdate (18+ check), home barangay, address, emergency contact.
   2. Vehicle: type (Habal-habal / Pedicab), plate or body number, make, color.
   3. **Driver's license**: license number, expiry date (date picker, must be in the future), restriction codes.
   4. **Photos** (camera first, gallery allowed): license **front**, license **back**, **selfie holding the license**, vehicle showing the plate, OR/CR (habal-habal), LGU permit (if required), profile photo. Each with an on-screen guide frame, preview, retake, and compression before upload (max 1600 px, JPEG 80). Upload with progress and retry.
   5. **Consent**: tracking-while-online consent and Data Privacy notice (both required).
   6. Review & **Submit for approval**.
3. **Waiting for approval**: status timeline (Submitted → Under review → Approved). Shows admin messages: rejected reason, or **"Please re-upload: License back (blurry)"** with a button that jumps straight to that photo. Pull to refresh + FCM push when the status changes. **The driver cannot reach the Home screen until approved.**
4. **Home (approved)**: big **Go Online / Go Offline** switch, today's trips, rating, license expiry reminder banner (30 / 7 days), `PoweredByEAJ()` footer.
5. **Offer**: full-screen card with sound + vibration + heads-up notification: pickup distance, pickup details, drop-off, passenger count, note, **20 s countdown**, Accept / Decline. "Already taken" message if another driver won.
6. **Trip**: map with the pickup pin and navigation button (opens Google Maps navigation intent), Call passenger, **Arrived**, **Start trip**, **Complete**, **No-show** (enabled 5 min after Arrived), SOS.
7. **Suspended / license expired**: explains why and how to fix (upload a new license → back to pending).
8. **Profile**: shows documents (read-only after approval); editing license/plate/vehicle warns "This will send your account back for approval".
9. **About**: `EajAboutCard()` → Facebook page.

## Tracking (foreground service)
1. `DriverLocationService` declared with `android:foregroundServiceType="location"`, permissions `ACCESS_FINE_LOCATION`, `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_LOCATION`, `POST_NOTIFICATIONS` (13+). Start it **only from the visible Go Online tap**, using `ServiceCompat.startForeground(..., FOREGROUND_SERVICE_TYPE_LOCATION)`.
2. Persistent notification: "MabiGo: You're online, location shared with the LGU" + Go Offline action.
3. Intervals: idle 15 s / 25 m; on trip 3–4 s / 10 m (switch automatically on accept/complete).
4. Points go to Room `queued_locations` first, then a sender posts batches to `/driver/location` every 5 s (idle: 15 s). On failure keep them and retry with backoff; WorkManager flushes leftovers after reconnect or reboot.
5. Heartbeat: if the API answers `NOT_APPROVED` or `SUSPENDED`, stop the service and show the matching screen.
6. Battery optimisation guide screen (shown once) for Oppo, Vivo, Xiaomi, Realme, Samsung, with a button to the right settings page.
7. Background location (`ACCESS_BACKGROUND_LOCATION`) is requested only on Android 10+ and only with an in-app explanation first; on Android 6–9 the foreground service is enough.
8. Stop tracking completely when the driver goes offline.

## Acceptance checklist
- [ ] New driver can't go online until an admin approves them in the panel
- [ ] Rejected document → driver sees the reason, re-uploads only that photo, resubmits
- [ ] Approved driver online → appears on the admin Live Map and moves in real time
- [ ] Airplane mode for 2 minutes during a trip → points arrive in order after reconnect; admin history shows no gap
- [ ] Two drivers accept the same offer → one sees "Already taken"
- [ ] License expiry date reached (simulate) → driver auto-suspended
- [ ] Works on Android 6.0 and Android 14+

## Commit
`feat(driver): license registration, approval gate, offers, foreground tracking` → tag `v0.8-driver`
