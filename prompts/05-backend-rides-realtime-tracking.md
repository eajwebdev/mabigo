# Prompt 05: Rides, matching and real-time tracking (API + Reverb)

**Before you start:** read `00-PROJECT-BRIEF.md` sections 3.3 and 3.4.

## Goal
The full booking lifecycle, reliable driver matching, and live location tracking for every online driver.

## Endpoints
| Method | Endpoint | Who | Does |
| --- | --- | --- | --- |
| GET | `/barangays`, `/places` | guest, driver | Cached lists |
| GET | `/fare/estimate?type&from&to` | guest | Distance (straight line × 1.4) and fare from the fare matrix |
| GET | `/drivers/nearby?lat&lng&type` | guest | Count + positions rounded to ~100 m (privacy) of online approved drivers |
| POST | `/rides` | guest | Book: pickup lat/lng, pickup_address, pickup_details, dropoff lat/lng or place/barangay, dropoff_details, passenger_count, note, vehicle_type |
| GET | `/rides/{id}` | ride parties | Status, driver card, last driver location (polling fallback) |
| POST | `/rides/{id}/cancel` | ride parties | With reason |
| POST | `/rides/{id}/rate` | guest | 1–5 + comment |
| POST | `/rides/{id}/sos` | ride parties | Emergency alert |
| POST | `/rides/{id}/report` | ride parties | No-show / complaint |
| POST | `/driver/online`, `/driver/offline` | approved driver | Availability |
| POST | `/driver/location` | approved driver | **Batch** of points `[ {lat,lng,accuracy,speed,bearing,recorded_at} ]` |
| GET | `/driver/offers/current` | approved driver | Pending offer (fallback if push missed) |
| POST | `/rides/{id}/accept`, `/decline` | offered driver | Atomic accept |
| POST | `/rides/{id}/arrived`, `/start`, `/complete` | assigned driver | Status changes |
| POST | `/broadcasting/auth` | guest, driver, admin | Private channel auth |

## Business rules
1. **Booking validation**: passenger_count ≤ setting max for the vehicle type; guest has no other active ride; pickup inside the Mabinay service area polygon (setting; placeholder bounding box for now).
2. **Matching job** `DispatchRide`: find nearest 5 `available` drivers within the search radius → create `ride_offers` → broadcast `RideOffered` on `private-driver.{id}` **and** send FCM data message. Offer timeout 20 s.
3. **Escalation**: if no accept after 30 s, widen radius ×2 and offer the next 5; after 3 minutes set `expired` and notify the guest.
4. **Atomic accept**: single query `UPDATE rides SET driver_id=?, status='accepted', accepted_at=NOW() WHERE id=? AND status='searching'`; affected rows 0 → `409 code: ALREADY_TAKEN`. Mark the driver `on_ride = 1`. Broadcast `RideTaken` to the other offered drivers.
5. **Status machine** enforced in one `RideStateMachine` class; invalid transitions → `422 code: INVALID_TRANSITION`. Each change broadcasts `RideStatusChanged` on `private-ride.{id}` and sends FCM to the other party.
6. **No-show**: driver can mark no-show only after `arrived` + 5 minutes → ride `no_show`, increments guest no_show_count, applies the auto-block rule from the brief.

## Tracking (every driver)
1. `/driver/location` accepts up to 100 points per call (offline queue flush). Ignore points with accuracy > 100 m or older than 24 h; dedupe by recorded_at.
2. Always: update `drivers.location` + `location_at` with the newest point, insert all points into `driver_locations`.
3. If the driver has an active ride: also insert into `ride_locations` and broadcast `DriverLocationUpdated` on `private-ride.{id}` (latest point only).
4. Broadcast to `private-admin` throttled to once per 5 s per driver for the Live Map.
5. **Stale driver**: a scheduled job every minute marks drivers offline if no location for 3 minutes while online (and alerts admin if they had an active ride).
6. **Retention jobs** (daily): delete `driver_locations` older than 30 days and `ride_locations` older than 90 days (from settings).

## Channels (`routes/channels.php`)
- `driver.{driverId}`: only that driver.
- `ride.{rideId}`: only the ride's guest and assigned driver.
- `admin`: users with admin roles.
- **No public channel ever carries a location.**

## Share-trip page
`GET /t/{token}` (web): a read-only page a passenger can send to family showing the driver, plate and live position until the ride ends; footer `<x-eaj-credit />` → Facebook page.

## Tests
- Two drivers accepting at the same time: exactly one wins.
- Location batch with out-of-order and duplicate points stores correctly.
- Driver silent for 3 minutes goes offline.
- Retention jobs delete only old rows.
- Guest cannot book twice; passenger count above the limit rejected.

## Commit
`feat(api): rides, atomic matching, live tracking, retention` → tag `v0.5-rides-realtime`
