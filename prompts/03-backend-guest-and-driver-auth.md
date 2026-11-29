# Prompt 03: Guest passengers + driver registration with license (API)

**Before you start:** read `00-PROJECT-BRIEF.md` sections 3.1 and 3.2 carefully.

## Goal
Passengers get a guest session with no registration. Drivers register with phone OTP and upload their driver's license and documents, then wait for admin approval.

## Part A: Guest passengers (no registration)
1. `POST /api/v1/guest/session` body `{ device_uuid, name, phone }`
   - Normalizes PH mobile numbers to `+639XXXXXXXXX`; rejects invalid ones.
   - Creates or updates the `guests` row for that device; returns a Sanctum token with ability `guest`.
   - Rejects with `code: BLOCKED` if the phone or device is in `blocked_contacts` or `blocked_until` is in the future.
   - If setting `require_passenger_otp` is true, returns `code: OTP_REQUIRED` and the app must call the OTP endpoints first (build the code path now, keep it switched off).
2. `PUT /api/v1/guest/profile` to change name or phone.
3. Middleware `guest.active`: re-checks blocks on every guest request.

## Part B: Driver registration
1. `POST /api/v1/driver/otp/request` `{ phone }`: 6-digit code via SMS (driver for the gateway behind an interface `SmsSender`; implement a `LogSmsSender` for local dev and one real PH gateway). Rate limit 3 per 10 minutes per phone; code valid 5 minutes, max 5 attempts.
2. `POST /api/v1/driver/otp/verify` `{ phone, code }`: creates `users` (role driver) + empty `drivers` row with status `draft` if new; returns token with ability `driver`.
3. `POST /api/v1/driver/profile` (multipart or JSON + separate uploads):
   - full_name, birthdate (**must be 18+**), barangay_id, address, emergency_contact_name, emergency_contact_phone
   - vehicle_type, plate_no (required for habal-habal) or body_no (pedicab), vehicle_color, vehicle_make
   - license_no (**required**), license_expires_at (**required, must be in the future**), license_restriction_codes (optional text)
   - lgu_permit_no (required only if setting `require_lgu_permit`)
   - consent_tracking (**must be true**), consent_privacy (**must be true**)
4. `POST /api/v1/driver/documents` `{ type, file }`: one call per document. Accept JPG/PNG/HEIC up to 8 MB, convert to JPG, resize to max 1600 px, strip EXIF location, store on the private `documents` disk. Required types: `license_front`, `license_back`, `selfie_with_license`, `vehicle_photo`, `profile_photo`, and `or_cr` for habal-habal; `lgu_permit` if required.
5. `POST /api/v1/driver/submit`: validates that the profile is complete and all required documents exist → status `pending`, logs to `driver_status_logs`, notifies admins (database notification + Reverb event `DriverSubmitted` on `private-admin`).
6. `GET /api/v1/driver/me`: profile, status, per-document status + reject reasons, so the app can show "Waiting for approval", "Rejected: reason", or "Please re-upload: License back (blurry)".
7. Changing license_no, license_expires_at, plate_no, vehicle_type or re-uploading a license document **after approval** sets status back to `pending` and forces the driver offline.
8. Policies: only drivers with status `approved` can call any `/driver/online`, `/driver/location`, `/rides/*/accept` endpoint (`403 code: NOT_APPROVED`).

## Tests
- Under-18 birthdate rejected; expired license rejected; missing required document blocks submit.
- Guest blocked phone gets `BLOCKED`; second guest on same device updates rather than duplicates.
- Pending driver cannot go online.
- Editing the license after approval returns the driver to `pending`.

## Acceptance checklist
- [ ] Postman/Insomnia collection exported to `docs/api/` covering every endpoint above
- [ ] Documents are not reachable by any public URL
- [ ] All tests pass

## Commit
`feat(api): guest sessions, driver otp, license documents, submit for approval` → tag `v0.3-auth`
