# MabiGo API v1

Base URL: `https://api.<domain>/api/v1` (local: `http://localhost:8000/api/v1`, Android emulator: `http://10.0.2.2:8000/api/v1`).

- **Postman / Insomnia:** import [`MabiGo-API.postman_collection.json`](MabiGo-API.postman_collection.json)
  (Insomnia imports Postman v2.1 collections). Regenerate with `php docs/api/build-collection.php`.
- **Auth:** `Authorization: Bearer <token>` (Sanctum). Guests get a token from `POST /guest/session`
  (ability `guest`), drivers from `POST /driver/otp/verify` (ability `driver`).
- **Errors** are always JSON:

```json
{ "message": "Human readable", "errors": { "field": ["..."] }, "code": "SNAKE_CASE_CODE" }
```

## Error codes

| Code | HTTP | Meaning |
| --- | --- | --- |
| `VALIDATION_FAILED` | 422 | Field errors in `errors` |
| `UNAUTHENTICATED` | 401 | Missing/invalid token |
| `FORBIDDEN` | 403 | Wrong kind of token for this endpoint |
| `NOT_FOUND` | 404 | |
| `METHOD_NOT_ALLOWED` | 405 | |
| `TOO_MANY_REQUESTS` | 429 | Rate limit (see `Retry-After`) |
| `SERVER_ERROR` | 500 | |
| `BLOCKED` | 403 | Guest phone/device blocked (message includes LGU contact) |
| `OTP_REQUIRED` | 403 | `require_passenger_otp` is on: request a code, resend with `otp_code` |
| `OTP_NOT_REQUIRED` | 409 | Guest OTP requested while the setting is off |
| `OTP_RATE_LIMITED` | 429 | More than 3 code requests in 10 minutes |
| `OTP_INVALID` / `OTP_EXPIRED` / `OTP_TOO_MANY_ATTEMPTS` | 422 | Wrong / old / locked code |
| `PHONE_IN_USE` | 422 | Number belongs to an admin account |
| `ACCOUNT_DISABLED` | 403 | Driver login disabled by admin |
| `UNSUPPORTED_IMAGE` | 422 | Photo could not be decoded (e.g. HEIC without server support) |
| `PROFILE_INCOMPLETE` | 422 | Submit blocked; `errors` lists every missing field and `documents.<type>` |
| `ALREADY_SUBMITTED` / `ALREADY_APPROVED` | 409 | |
| `NOT_APPROVED` | 403 | Driver not approved (online, location, offers, accept) |
| `SUSPENDED` | 403 | Driver suspended (app shows the reason) |
| `LICENSE_EXPIRED` | 403 | Approved driver whose license date has passed |

## Endpoints (Prompt 03)

| Method | Endpoint | Auth | Notes |
| --- | --- | --- | --- |
| GET | `/health` | none | `{status, time}` |
| POST | `/guest/session` | none | `{device_uuid, name, phone, otp_code?}` → `{token, guest}` |
| POST | `/guest/otp/request` | none | only when `require_passenger_otp` |
| GET | `/guest/me` | guest | |
| PUT | `/guest/profile` | guest | `{name?, phone?, otp_code?}` |
| PUT | `/guest/fcm-token` | guest | `{token}` |
| POST | `/driver/otp/request` | none | `{phone}` → `{expires_in, debug_code?}` (debug_code only in local debug) |
| POST | `/driver/otp/verify` | none | `{phone, code, device_name?}` → `{token, is_new, driver}` |
| GET | `/driver/me` | driver | status, documents, missing/rejected documents |
| POST | `/driver/profile` | driver | any subset of profile fields |
| POST | `/driver/documents` | driver | multipart `{type, file}` |
| POST | `/driver/submit` | driver | → `pending` |
| PUT | `/driver/fcm-token` | driver | `{token}` |
| POST | `/driver/online` | approved driver | `{lat?, lng?, accuracy?}` |
| POST | `/driver/offline` | driver | |
| POST | `/driver/logout` | driver | |

## Endpoints (Prompt 05: rides, matching, tracking)

| Method | Endpoint | Auth | Notes |
| --- | --- | --- | --- |
| GET | `/config` | none | max passengers, offer timeout, hotline, tracking intervals |
| GET | `/barangays`, `/places` | guest/driver | cached 10 min |
| GET | `/fare/estimate?type&from=lat,lng&to=lat,lng` | guest/driver | straight line × 1.4; `fare`, `fare_low`, `fare_high` |
| GET | `/drivers/nearby?lat&lng&type` | guest/driver | count + positions rounded to ~100 m |
| POST | `/rides` | guest | book; dispatches to the nearest 5 drivers |
| GET | `/rides`, `/rides/active` | guest | history; restore after app restart |
| GET | `/rides/{id}` | ride party | status, driver card, `driver_location`, `eta_minutes` (polling fallback) |
| POST | `/rides/{id}/cancel` | ride party | `{reason}` (required for drivers) |
| POST | `/rides/{id}/rate` | guest | `{score 1-5, comment}` after completion, once |
| POST | `/rides/{id}/sos` | ride party | `{lat,lng}` → admin alarm + SMS to LGU hotline (+ driver's emergency contact) |
| POST | `/rides/{id}/report` | ride party | `{type: no_show/rude/unsafe/overcharge/other, details}` |
| POST | `/driver/location` | approved driver | batch ≤ 100 points |
| GET | `/driver/offers/current` | approved driver | pending offer if push/socket was missed |
| POST | `/rides/{id}/accept`, `/decline` | offered driver | atomic accept |
| POST | `/rides/{id}/arrived`, `/start`, `/complete`, `/no-show` | assigned driver | state machine |
| GET | `/driver/rides`, `/driver/rides/active`, `/driver/stats` | driver | |
| POST | `/broadcasting/auth` | guest/driver | private channel auth (Pusher protocol) |

More error codes: `ACTIVE_RIDE_EXISTS` (409), `TOO_MANY_PASSENGERS` (422), `OUTSIDE_SERVICE_AREA` (422),
`TOO_MANY_BOOKINGS` (429), `ALREADY_TAKEN` (409), `OFFER_EXPIRED` (409), `NOT_OFFERED` (403/409),
`DRIVER_BUSY` (409), `NOT_ONLINE` (409), `INVALID_TRANSITION` (422), `NOT_RIDE_PARTY` (403),
`NO_SHOW_TOO_EARLY` (422), `NOT_COMPLETED` (422), `ALREADY_RATED` (409).

### Real time

Reverb (Pusher protocol). Apps authenticate private channels at `POST /api/v1/broadcasting/auth` with the Bearer token.

| Channel | Who | Events |
| --- | --- | --- |
| `private-driver.{driverId}` | that driver | `RideOffered`, `RideTaken`, `RideOfferClosed`, `DriverStatusChanged`, `DriverWentOffline` |
| `private-ride.{rideId}` | passenger + assigned driver | `RideStatusChanged`, `DriverLocationUpdated` |
| `private-admin` | admins (web session) | `DriverLocationUpdated` (≤ 1 per 5 s per driver), `DriverWentOffline`, `DriverSubmitted`, `RideStatusChanged`, `SosRaised` |

No public channel ever carries a location. The share-trip page `/t/{token}` polls `/t/{token}/status`.

### Scheduler

`mabigo:dispatch-tick` (every 5 s: offer timeout 20 s, widen ×2 after 30 s, expire after 3 min),
`mabigo:stale-drivers` (every minute: silent 3 min → offline), `mabigo:prune-locations` (daily: 30/90-day retention),
`mabigo:license-check` (daily: 30/7-day warnings, auto-suspend on expiry).

Document types: `license_front`, `license_back`, `selfie_with_license`, `vehicle_photo`, `or_cr` (habal-habal),
`lgu_permit` (if `require_lgu_permit`), `profile_photo`. Files are never available through a public URL;
admins view them through short-lived signed links only.
