# MabiGo: Project Brief (read this before every prompt)

> Every prompt in `/prompts` assumes the AI coding agent has read this file first.
> When a prompt and this brief disagree, **this brief wins**.

## 1. What we are building

**MabiGo** is a habal-habal (motorcycle taxi) and pedicab booking app for the
**Municipality of Mabinay, Negros Oriental, Philippines**. Residents book a pickup;
LGU-approved drivers nearby receive it and accept. Every driver is tracked live.

It is built **free of charge** for the LGU of Mabinay by
**EAJ Web Development Services** (Edwin Abril Jr., Lead Developer, eajwebdev.com).
In exchange, EAJ branding appears permanently in the apps (see section 7).

## 2. The three products

| Product | Who uses it | Tech |
| --- | --- | --- |
| **MabiGo** (Passenger app) | Any resident. **No registration, no account.** | Android, Kotlin + Jetpack Compose |
| **MabiGo Driver** (Driver app) | Habal-habal and pedicab drivers. **Must register, upload a driver's license, and be approved by an admin.** | Android, Kotlin + Jetpack Compose |
| **MabiGo Admin** (web) | LGU staff and EAJ | Laravel 12 + Livewire + Tailwind (TALL) |
| Backend API + real time | All of the above | Laravel 12, PHP 8.3+, MySQL 8, Laravel Reverb, Sanctum, Queues |

## 3. Non-negotiable business rules

### 3.1 Passengers (customers) do NOT register
- No sign-up, no password, no OTP by default.
- First launch asks only for **name** and **mobile number** (so the driver can call). Saved on the device; editable later.
- The app creates an anonymous **guest session**: `POST /api/v1/guest/session` with a device UUID returns a Sanctum token bound to a `guests` row.
- Anti-abuse instead of accounts:
  - Max **1 active booking** per guest/device/phone at a time.
  - Rate limit: 5 booking attempts per 10 minutes per device.
  - Drivers can report a **no-show**; 3 no-shows in 30 days auto-blocks the device + phone for 7 days.
  - Admin can block a phone number or device permanently.
  - Optional setting `require_passenger_otp` (default **false**) lets the LGU turn on SMS verification later without an app update.

### 3.2 Drivers MUST be legit: registration + driver's license + admin approval
A driver cannot go online, see bookings, or appear on the map until an admin approves them.

Required at registration:
- Full name, mobile number (**verified by SMS OTP**), birthdate (must be 18+), home barangay, address
- Vehicle type: `habal_habal` or `pedicab`
- **Driver's license**: license number, expiry date, **photo of front**, **photo of back**
- **Selfie holding the license** (face and license visible)
- Vehicle: plate number (or body number for pedicab), **photo of the vehicle showing the plate**
- **OR/CR** photo (vehicle registration) for motorcycles
- LGU permit / franchise number + photo (**optional**; LGU setting `require_lgu_permit`, default false)
- Emergency contact name + number
- Agreement checkbox: consent to live location tracking while online + Data Privacy notice

Approval workflow (`drivers.status`):
`pending` → `approved` | `rejected` (reason required) | `resubmit` (admin lists which documents to redo)
`approved` → `suspended` (reason required) → `approved`

- Every status change is written to `driver_status_logs` with the admin's user id and reason, and the driver gets an SMS + push.
- **License expiry**: a daily job warns the driver 30 and 7 days before expiry and **auto-suspends** on the expiry date until a new license is uploaded and re-approved.
- Admin review screen shows all photos side by side, zoomable, with the typed license number next to the license photo.
- Changing the license, plate or vehicle type after approval sends the driver back to `pending`.

### 3.3 Tracking for every driver
- **While online**, every approved driver's location is tracked: every **15 s / 25 m** when idle, every **3–4 s / 10 m** on a trip.
- Admin **Live Map** shows all online drivers (color by status: idle, offered, on trip) and can **follow one specific driver** in real time.
- Admin **Driver History**: pick a driver + date, replay the route on the map, with trips marked.
- Every trip stores a full breadcrumb (`ride_locations`). Raw idle tracking (`driver_locations`) is kept **30 days**; trip breadcrumbs **90 days**; then deleted by a scheduled job (Data Privacy Act, RA 10173).
- Passenger sees the assigned driver live from acceptance to drop-off; driver sees the passenger's pickup pin.
- Driver app shows a permanent notification "MabiGo: You're online, location shared" while tracked. **No tracking when offline.**

### 3.4 Booking flow (Grab-style)
1. Passenger opens app → GPS detects location → pickup pin set automatically (draggable).
2. Passenger adds **pickup details** (landmark), chooses **drop-off** (search barangay/place or drop a pin), sets **number of passengers** (stepper, max per vehicle type from settings: habal-habal 2, pedicab 3 by default), optional note, vehicle type.
3. Book → request goes to the nearest 5 online approved drivers of that type (WebSocket + FCM).
4. First driver to accept wins (atomic update). Others get "Already taken".
5. Passenger sees driver card (photo, name, plate, **"LGU Verified"** badge), live position, ETA, call button.
6. Statuses: `searching → accepted → arrived → on_trip → completed` (+ `cancelled`, `expired`, `no_show`).
7. Passenger rates driver 1–5. Cash payment to driver; fare shown from the LGU fare matrix.

## 4. Tech decisions (already made, do not change)

- **Android**: Kotlin, Jetpack Compose, Material 3, MVVM + unidirectional state, Hilt, Navigation Compose, Coroutines/Flow, Retrofit + OkHttp + kotlinx.serialization, Room, DataStore, WorkManager, Coil.
- **minSdk 23 (Android 6.0)**, targetSdk = current Google Play requirement. Must run on 1–2 GB RAM phones.
- **Maps**: Google Maps SDK for Android via `maps-compose`. Location via `FusedLocationProviderClient`.
- **Real time**: Laravel Reverb (Pusher protocol) + `pusher-java-client` on Android. Private channels only.
- **Push**: Firebase Cloud Messaging.
- **Backend**: Laravel 12, MySQL 8 (spatial `POINT` columns, SRID 4326), Sanctum tokens, Redis optional.
- **Never** connect Android directly to MySQL. Everything goes through the API.
- **Editors**: Android Studio for the Android project; VS Code for Laravel.
- **TLS**: server certificate must be trusted by Android 6/7 (Let's Encrypt is NOT trusted on Android ≤ 7.0 since Sept 2024). Use a CA such as Sectigo, and test on an Android 6 phone.
- Phones without Google Play services (e.g. Huawei since 2019) are out of scope.

## 5. Repositories

```
mabigo-api/        Laravel 12: REST API, Reverb, Admin panel (Livewire), jobs
mabigo-android/    One Android Studio project, two apps + shared core modules
  app-passenger/   applicationId ph.mabinay.mabigo
  app-driver/      applicationId ph.mabinay.mabigo.driver
  core/{model,network,realtime,location,database,datastore,designsystem,map}
```

## 6. Brand

| Token | Value |
| --- | --- |
| Navy | `#0A1235` |
| Deep navy | `#1B2760` |
| Pink | `#D81B60` |
| Bright pink | `#FF3D7F` |
| Slate (secondary text) | `#64748B` |
| Success / online | `#22C55E` |
| Font | Poppins (Bold for headings, Medium/Regular for body) |

- Logos: `assets/mabigo/` (see its README for which file to use where).
- Passenger app icon / driver app icon: `assets/mabigo/android/`. The driver app adds a small "DRIVER" badge to the icon (generate in Android Studio Image Asset from `mabigo-mark-white.svg` on a pink background to tell the two apps apart).

## 7. EAJ credit (mandatory, in exchange for the free build)

The EAJ logo and name must appear in these places, and **tapping/clicking the EAJ logo or name always opens EAJ's official Facebook page:**
**https://www.facebook.com/eajwebdev**

| Where | What |
| --- | --- |
| Splash screen (both apps) | MabiGo logo + "Developed by EAJ Web Development Services" + EAJ mark |
| Footer on main screens (both apps) | `PoweredByEAJ()` composable: EAJ mark + "Powered by EAJ Web Development Services". **Clickable → Facebook page** |
| About screen (both apps) | Full EAJ logo, "Built and donated to the LGU of Mabinay by EAJ Web Development Services", Edwin Abril Jr., Lead Developer. Logo + "Visit us on Facebook" button → Facebook page |
| Admin panel | Footer on every page with EAJ mark, link → Facebook page (`target="_blank" rel="noopener"`) |
| Admin login page | EAJ credit under the login card, link → Facebook page |
| Share-trip web page | Footer credit, link → Facebook page |
| Google Play listing | Credit in description |

Android: open the link with `Intent(Intent.ACTION_VIEW, Uri.parse(EAJ_FACEBOOK_URL))`. If the Facebook app is installed, Android offers it; otherwise the browser opens. Wrap in `try/catch ActivityNotFoundException`. A ready-made composable is in `starter/android/PoweredByEAJ.kt`.

EAJ assets: `assets/eaj/` (`eaj-mark-on-dark.png` for navy backgrounds, `eaj-mark-on-light.png` for white backgrounds, full logos too).

## 8. Language & UX

- UI language: English with Binisaya touches where natural ("Sakay na!", "Salamat sa pagsakay!"). All strings in `strings.xml` so a full Binisaya translation can be added.
- Large touch targets (≥ 48 dp), readable on cheap phones in sunlight.
- Every screen handles: loading, empty, error, no internet (with retry), GPS off (with button to settings).
- The visual reference is `docs/prototype/mabigo-prototype.html` (open in a browser). **Exception:** the prototype shows passenger name/phone fields; in the real app these are asked once on first launch, then remembered.

## 9. Workflow rules for the AI agent

- Work **one prompt at a time**, in order. Do not start the next phase until the current one's acceptance checklist passes.
- End every prompt with a **git commit and tag** exactly as written in the prompt.
- Write tests for business rules (approval, atomic accept, guest limits, tracking retention).
- Never hardcode secrets. Use `.env` (backend) and `local.properties` + Secrets Gradle Plugin (Android).
- Reference schema: `starter/backend/schema-reference.sql`. Reference env: `starter/backend/.env.example`.
