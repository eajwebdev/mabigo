# Prompt 07: Passenger app (no registration, Grab-style booking)

**Before you start:** read `00-PROJECT-BRIEF.md` sections 3.1 and 3.4. Visual reference: `docs/prototype/mabigo-prototype.html`.

## Goal
A resident installs MabiGo, types their name and number once, and books a habal-habal or pedicab in a few taps. **No account, no password.**

## Screens
1. **Welcome (first launch only)**: MabiGo logo, "Sakay na, Mabinayanon!", fields: name, mobile number (PH format helper `09XX XXX XXXX`), Data Privacy notice checkbox, Continue. Calls `POST /guest/session` with a generated device UUID (stored in DataStore). No OTP unless the API answers `OTP_REQUIRED`.
2. **Home / Book** (map on top ~45%, bottom sheet):
   - Location permission request with a friendly explanation; GPS-off banner with a "Turn on" button.
   - Auto-detects location, drops the **pickup pin** with an accuracy circle; draggable; reverse-geocoded label (Google Geocoder, fall back to nearest barangay name).
   - Fields: **Pickup details** (landmark), **Drop-off** (search places/barangays or "Choose on map"), **Vehicle** (Habal-habal / Pedicab), **Passengers** stepper (limits from settings), **Note to driver** (optional).
   - Shows nearby online driver count + approximate fare range from `/fare/estimate`.
   - **Book MabiGo** button.
   - `PoweredByEAJ()` footer.
3. **Searching**: radar animation over the map, "Finding a driver near you…", Cancel button. Listens on `private-ride.{id}`; falls back to polling `GET /rides/{id}` every 5 s if the socket is down.
4. **Driver found / tracking**: driver card (photo, name, plate, vehicle, **LGU Verified** badge, rating), **live driver marker** animated toward the pickup, ETA, buttons: Call driver (`ACTION_DIAL`), Share trip (share link `/t/{token}`), SOS, Cancel (with reason). "Last updated X s ago" if updates stop.
5. **On trip**: the same map follows the driver to the drop-off; SOS stays visible.
6. **Completed**: fare reminder (cash), star rating + comment, "Book again".
7. **History**: rides on this device (from the API by guest token).
8. **Profile**: edit name/number; clear data.
9. **About**: MabiGo logo, version, `EajAboutCard()` (full EAJ logo, credit text, **Visit us on Facebook** → https://www.facebook.com/eajwebdev), privacy policy link.

## Behaviour
- Restore an active ride after the app is killed (ask `GET /rides/active` on launch).
- FCM data messages for `RideAccepted`, `DriverArrived`, `RideCompleted`, `RideExpired` show notifications when the app is in the background.
- All strings in `strings.xml`; numbers formatted as ₱.
- The passenger app must **not** declare background location permission.

## Acceptance checklist
- [ ] Fresh install → name + number → booked in under 30 seconds
- [ ] Booking appears on the driver test client; acceptance switches the passenger screen to tracking instantly
- [ ] Turning off Wi-Fi/data during tracking shows "last updated", then recovers automatically
- [ ] Blocked phone shows a clear message with the LGU contact
- [ ] Works on Android 6.0 and Android 14+
- [ ] EAJ footer and About card open the Facebook page

## Commit
`feat(passenger): guest onboarding, booking, live tracking, rating` → tag `v0.7-passenger`
