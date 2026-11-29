# Prompt 02: Database schema (MySQL 8)

**Before you start:** read `00-PROJECT-BRIEF.md`. Use `starter/backend/schema-reference.sql` as the reference; turn it into Laravel migrations.

## Goal
All tables, models, enums, relationships, factories and seeders for MabiGo.

## Tables (see the reference SQL for every column)
| Table | Notes |
| --- | --- |
| `users` | Admin and driver logins (role: `super_admin`, `admin`, `driver`) |
| `guests` | Passengers without accounts: device_uuid, name, phone, blocked_until, no_show_count |
| `otp_codes` | Driver phone verification (and passenger OTP if the setting is on) |
| `barangays` | Mabinay barangays with `center POINT` |
| `places` | Common drop-off landmarks (Municipal Hall, public market, schools); admin-managed |
| `drivers` | Profile, vehicle, **license fields**, status, online state, current `location POINT` |
| `driver_documents` | One row per uploaded file: type (`license_front`, `license_back`, `selfie_with_license`, `vehicle_photo`, `or_cr`, `lgu_permit`, `profile_photo`), path, status (`pending`/`accepted`/`rejected`), reject_reason |
| `driver_status_logs` | Every approval / rejection / suspension with admin id + reason |
| `driver_locations` | Idle/online tracking points (retention 30 days) |
| `rides` | Booking from request to finish; belongs to `guest` and (after accept) `driver` |
| `ride_offers` | Which drivers were offered which ride, and their response |
| `ride_locations` | Trip breadcrumb (retention 90 days) |
| `ratings` | Guest rates driver |
| `reports` | Driver reports passenger no-show / passenger reports driver |
| `fare_matrix` | LGU-approved fares per vehicle type |
| `settings` | Key/value overrides of `config/mabigo.php` |
| `sos_alerts` | Emergency button presses |
| `blocked_contacts` | Blocked phone numbers / device UUIDs |
| `audit_logs` | Admin actions |

## Tasks
1. Migrations in dependency order. Spatial columns: `POINT NOT NULL SRID 4326` + `SPATIAL INDEX`. Add regular indexes on all foreign keys, `drivers(status, is_online, vehicle_type)`, `rides(status, created_at)`, `driver_locations(driver_id, recorded_at)`.
2. PHP enums: `DriverStatus`, `VehicleType`, `RideStatus`, `DocumentType`, `DocumentStatus`, `UserRole`.
3. Models with casts (enums, dates, a `Point` value object cast for spatial columns using `ST_GeomFromText` / `ST_X` / `ST_Y`).
4. A `Driver::scopeAvailable($type)` scope: `status = approved AND is_online = 1 AND license_expires_at >= today AND on_ride = 0`.
5. A `Driver::scopeNearest($lat, $lng, $km)` scope: bounding-box prefilter + `ST_Distance_Sphere` ordering.
6. Seeders:
   - `BarangaySeeder`: placeholder list with approximate centers, marked `TODO: replace with official LGU list + coordinates`.
   - `SettingsSeeder` from `config/mabigo.php`.
   - `FareMatrixSeeder`: placeholder rows marked `TODO: LGU-approved values`.
   - `SuperAdminSeeder`: credentials from `.env` (`ADMIN_EMAIL`, `ADMIN_PASSWORD`).
   - Demo factories: 20 drivers in mixed statuses, 50 rides.
7. Tests: spatial nearest query returns drivers ordered by distance; `available` scope excludes pending, suspended, expired-license and offline drivers.

## Acceptance checklist
- [ ] `php artisan migrate:fresh --seed` works on MySQL 8
- [ ] Nearest-driver query uses the spatial index (check with `EXPLAIN`)
- [ ] All tests pass

## Commit
`feat(api): database schema, models, enums, seeders` → tag `v0.2-schema`
