# Prompt 04: LGU admin panel (driver approval + live tracking)

**Before you start:** read `00-PROJECT-BRIEF.md` sections 3.2, 3.3 and 7.

## Goal
A Livewire + Tailwind admin panel where LGU staff approve legit drivers, track every driver live, and manage fares, settings and emergencies.

## Pages
1. **Login** (email + password, throttled). MabiGo logo on top; under the card `<x-eaj-credit />` linking to https://www.facebook.com/eajwebdev.
2. **Dashboard**: counts (pending approvals, drivers online now, rides today, open SOS), a small live map, recent rides.
3. **Driver Approvals** (the most important page):
   - Queue of `pending` drivers, oldest first, with a badge count in the sidebar.
   - Review screen: all documents side by side (license front, back, selfie with license, vehicle with plate, OR/CR, permit), click to zoom/rotate.
   - Typed data shown next to the matching photo: license number and expiry beside the license; plate beside the vehicle photo; name and birthdate beside the selfie.
   - Per-document Accept / Reject (with reason, e.g. "blurry", "expired", "name does not match").
   - Final buttons: **Approve driver**, **Ask to resubmit** (requires at least one rejected document), **Reject** (reason required). Approve is disabled until every required document is accepted and the license is not expired.
   - Confirmation modal; writes `driver_status_logs` + `audit_logs`; sends SMS + FCM to the driver.
4. **Drivers**: searchable list (name, plate, license no, barangay, status, online, license expiry). Driver detail with documents, status history, rides, ratings, reports. Actions: suspend (reason), reinstate, force offline. Highlight licenses expiring within 30 days.
5. **Live Map** (tracking every driver):
   - Google Maps JavaScript map of Mabinay with all online drivers, updated in real time via Reverb `private-admin` channel (`DriverLocationUpdated` throttled to the admin channel every 5 s per driver).
   - Marker color: green idle, amber offered, pink on trip. Pedicab vs habal-habal icons.
   - Click a driver → side panel (photo, plate, phone, current ride) + **Follow** button that keeps the map centered on that driver.
   - Filter by vehicle type, status, barangay.
6. **Driver History**: choose driver + date → replay the route from `driver_locations` and `ride_locations` with a time slider; trips highlighted; export CSV.
7. **Rides**: list and detail (route map, timeline of statuses, passenger guest info, driver, rating). Filters by date, status, barangay.
8. **SOS Alerts**: real-time list with sound + browser notification; map with the location; Mark handled (note required).
9. **Reports & Blocks**: no-show and complaint reports; block phone/device; unblock.
10. **Fare Matrix**: per vehicle type: base fare, per km, minimum fare, effective date, ordinance number.
11. **Settings**: max passengers per vehicle type, search radius, offer timeout, retention days, `require_passenger_otp`, `require_lgu_permit`, barangays and places (with map pin picker).
12. **Admins** (super_admin only): manage admin accounts and roles.
13. **About**: full EAJ logo (`assets/eaj/eaj-logo-full-on-light.png`), "Built and donated to the LGU of Mabinay by EAJ Web Development Services", Edwin Abril Jr., Lead Developer, button "Visit EAJ on Facebook" → https://www.facebook.com/eajwebdev.

## Rules
- `<x-eaj-credit />` footer on every page.
- Document images are streamed through an authenticated controller, never a public URL.
- All admin actions recorded in `audit_logs`.
- Mobile-friendly so LGU staff can approve from a phone.

## Acceptance checklist
- [ ] An admin can approve a seeded pending driver end to end; the driver receives SMS/FCM
- [ ] Approve is blocked when the license is expired or a document is not accepted
- [ ] Live Map shows seeded online drivers moving (use a `php artisan mabigo:simulate-drivers` command that moves 10 fake drivers around Mabinay)
- [ ] Follow mode keeps one driver centered
- [ ] Driver History replays a day of movement
- [ ] EAJ footer link opens the Facebook page in a new tab on every page

## Commit
`feat(admin): driver approval, live map tracking, history, fares, settings` → tag `v0.4-admin`
