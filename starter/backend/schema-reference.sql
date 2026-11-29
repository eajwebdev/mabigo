-- =====================================================================
-- MabiGo: reference MySQL 8 schema
-- Use this as the source of truth when writing Laravel migrations (Prompt 02).
-- Engine InnoDB, charset utf8mb4. Spatial columns use SRID 4326 (lat/lng).
-- =====================================================================

SET NAMES utf8mb4;

-- ---------- Accounts ----------
CREATE TABLE users (
  id               BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  role             ENUM('super_admin','admin','driver') NOT NULL,
  name             VARCHAR(150) NOT NULL,
  email            VARCHAR(190) NULL UNIQUE,          -- admins
  phone            VARCHAR(20)  NULL UNIQUE,          -- drivers, +639XXXXXXXXX
  phone_verified_at TIMESTAMP NULL,
  password         VARCHAR(255) NULL,                 -- admins only; drivers use OTP
  fcm_token        VARCHAR(255) NULL,
  is_active        TINYINT(1) NOT NULL DEFAULT 1,
  remember_token   VARCHAR(100) NULL,
  created_at TIMESTAMP NULL, updated_at TIMESTAMP NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- Passengers do NOT register: one row per device, created by POST /guest/session
CREATE TABLE guests (
  id               BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  device_uuid      CHAR(36) NOT NULL UNIQUE,
  name             VARCHAR(150) NOT NULL,
  phone            VARCHAR(20)  NOT NULL,
  phone_verified_at TIMESTAMP NULL,                   -- only if require_passenger_otp
  fcm_token        VARCHAR(255) NULL,
  no_show_count    SMALLINT UNSIGNED NOT NULL DEFAULT 0,
  blocked_until    TIMESTAMP NULL,
  last_seen_at     TIMESTAMP NULL,
  created_at TIMESTAMP NULL, updated_at TIMESTAMP NULL,
  INDEX idx_guests_phone (phone)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE otp_codes (
  id          BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  phone       VARCHAR(20) NOT NULL,
  purpose     ENUM('driver_login','guest_verify') NOT NULL,
  code_hash   VARCHAR(255) NOT NULL,
  attempts    TINYINT UNSIGNED NOT NULL DEFAULT 0,
  expires_at  TIMESTAMP NOT NULL,
  used_at     TIMESTAMP NULL,
  created_at TIMESTAMP NULL,
  INDEX idx_otp_phone (phone, purpose)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE blocked_contacts (
  id          BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  type        ENUM('phone','device') NOT NULL,
  value       VARCHAR(64) NOT NULL,
  reason      VARCHAR(255) NOT NULL,
  blocked_by  BIGINT UNSIGNED NULL,
  expires_at  TIMESTAMP NULL,                         -- NULL = permanent
  created_at TIMESTAMP NULL, updated_at TIMESTAMP NULL,
  UNIQUE KEY uq_block (type, value),
  FOREIGN KEY (blocked_by) REFERENCES users(id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ---------- Places ----------
CREATE TABLE barangays (
  id        INT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  name      VARCHAR(100) NOT NULL UNIQUE,
  center    POINT NOT NULL SRID 4326,
  is_active TINYINT(1) NOT NULL DEFAULT 1,
  created_at TIMESTAMP NULL, updated_at TIMESTAMP NULL,
  SPATIAL INDEX sp_barangay_center (center)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE places (
  id          INT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  barangay_id INT UNSIGNED NOT NULL,
  name        VARCHAR(150) NOT NULL,                  -- e.g. Municipal Hall, Public Market
  location    POINT NOT NULL SRID 4326,
  is_active   TINYINT(1) NOT NULL DEFAULT 1,
  created_at TIMESTAMP NULL, updated_at TIMESTAMP NULL,
  SPATIAL INDEX sp_places_location (location),
  FOREIGN KEY (barangay_id) REFERENCES barangays(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ---------- Drivers (must be approved by an admin) ----------
CREATE TABLE drivers (
  id                     BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  user_id                BIGINT UNSIGNED NOT NULL UNIQUE,
  status                 ENUM('draft','pending','approved','rejected','resubmit','suspended') NOT NULL DEFAULT 'draft',
  status_reason          VARCHAR(255) NULL,
  -- personal
  full_name              VARCHAR(150) NULL,
  birthdate              DATE NULL,                   -- must be 18+
  barangay_id            INT UNSIGNED NULL,
  address                VARCHAR(255) NULL,
  emergency_contact_name VARCHAR(150) NULL,
  emergency_contact_phone VARCHAR(20) NULL,
  -- vehicle
  vehicle_type           ENUM('habal_habal','pedicab') NULL,
  plate_no               VARCHAR(20) NULL,
  body_no                VARCHAR(20) NULL,
  vehicle_make           VARCHAR(60) NULL,
  vehicle_color          VARCHAR(30) NULL,
  -- DRIVER'S LICENSE (required)
  license_no             VARCHAR(30) NULL,
  license_expires_at     DATE NULL,
  license_restriction_codes VARCHAR(30) NULL,
  -- LGU permit (optional unless setting require_lgu_permit)
  lgu_permit_no          VARCHAR(40) NULL,
  -- consent
  consent_tracking_at    TIMESTAMP NULL,
  consent_privacy_at     TIMESTAMP NULL,
  -- approval
  submitted_at           TIMESTAMP NULL,
  approved_at            TIMESTAMP NULL,
  approved_by            BIGINT UNSIGNED NULL,
  -- live state / tracking
  is_online              TINYINT(1) NOT NULL DEFAULT 0,
  on_ride                TINYINT(1) NOT NULL DEFAULT 0,
  location               POINT NOT NULL SRID 4326,    -- seed with POINT(0 0) until first fix
  location_at            TIMESTAMP NULL,
  location_accuracy      DECIMAL(6,1) NULL,
  rating_avg             DECIMAL(3,2) NOT NULL DEFAULT 0,
  rating_count           INT UNSIGNED NOT NULL DEFAULT 0,
  created_at TIMESTAMP NULL, updated_at TIMESTAMP NULL,
  UNIQUE KEY uq_license (license_no),
  INDEX idx_drivers_avail (status, is_online, on_ride, vehicle_type),
  INDEX idx_license_exp (license_expires_at),
  SPATIAL INDEX sp_drivers_location (location),
  FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
  FOREIGN KEY (barangay_id) REFERENCES barangays(id),
  FOREIGN KEY (approved_by) REFERENCES users(id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE driver_documents (
  id            BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  driver_id     BIGINT UNSIGNED NOT NULL,
  type          ENUM('license_front','license_back','selfie_with_license','vehicle_photo','or_cr','lgu_permit','profile_photo') NOT NULL,
  path          VARCHAR(255) NOT NULL,                -- private 'documents' disk
  status        ENUM('pending','accepted','rejected') NOT NULL DEFAULT 'pending',
  reject_reason VARCHAR(255) NULL,
  reviewed_by   BIGINT UNSIGNED NULL,
  reviewed_at   TIMESTAMP NULL,
  created_at TIMESTAMP NULL, updated_at TIMESTAMP NULL,
  UNIQUE KEY uq_driver_doc (driver_id, type),         -- latest upload per type
  FOREIGN KEY (driver_id) REFERENCES drivers(id) ON DELETE CASCADE,
  FOREIGN KEY (reviewed_by) REFERENCES users(id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE driver_status_logs (
  id          BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  driver_id   BIGINT UNSIGNED NOT NULL,
  from_status VARCHAR(20) NULL,
  to_status   VARCHAR(20) NOT NULL,
  reason      VARCHAR(255) NULL,
  changed_by  BIGINT UNSIGNED NULL,                   -- NULL = system (e.g. license expiry job)
  created_at TIMESTAMP NULL,
  INDEX idx_dsl_driver (driver_id, created_at),
  FOREIGN KEY (driver_id) REFERENCES drivers(id) ON DELETE CASCADE,
  FOREIGN KEY (changed_by) REFERENCES users(id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- Tracking of EVERY online driver (retention: 30 days)
CREATE TABLE driver_locations (
  id          BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  driver_id   BIGINT UNSIGNED NOT NULL,
  location    POINT NOT NULL SRID 4326,
  accuracy    DECIMAL(6,1) NULL,
  speed       DECIMAL(6,2) NULL,                      -- m/s
  bearing     DECIMAL(5,1) NULL,
  recorded_at TIMESTAMP(3) NOT NULL,                  -- device time
  received_at TIMESTAMP(3) NOT NULL,                  -- server time
  UNIQUE KEY uq_dl (driver_id, recorded_at),
  INDEX idx_dl_time (recorded_at),
  FOREIGN KEY (driver_id) REFERENCES drivers(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ---------- Rides ----------
CREATE TABLE rides (
  id                BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  code              VARCHAR(12) NOT NULL UNIQUE,      -- e.g. MBG-7K2Q9
  share_token       CHAR(32) NOT NULL UNIQUE,         -- /t/{token}
  guest_id          BIGINT UNSIGNED NOT NULL,
  driver_id         BIGINT UNSIGNED NULL,
  vehicle_type      ENUM('habal_habal','pedicab') NOT NULL,
  status            ENUM('searching','accepted','arrived','on_trip','completed','cancelled','expired','no_show') NOT NULL DEFAULT 'searching',
  pickup            POINT NOT NULL SRID 4326,
  pickup_address    VARCHAR(255) NULL,
  pickup_details    VARCHAR(255) NULL,                -- landmark typed by passenger
  dropoff           POINT NOT NULL SRID 4326,
  dropoff_barangay_id INT UNSIGNED NULL,
  dropoff_place_id  INT UNSIGNED NULL,
  dropoff_details   VARCHAR(255) NULL,
  passenger_count   TINYINT UNSIGNED NOT NULL DEFAULT 1,
  note              VARCHAR(255) NULL,
  est_distance_km   DECIMAL(6,2) NULL,
  fare_estimate     DECIMAL(8,2) NULL,
  search_radius_km  DECIMAL(5,2) NULL,
  accepted_at TIMESTAMP NULL, arrived_at TIMESTAMP NULL, started_at TIMESTAMP NULL,
  completed_at TIMESTAMP NULL, cancelled_at TIMESTAMP NULL,
  cancelled_by      ENUM('guest','driver','admin','system') NULL,
  cancel_reason     VARCHAR(255) NULL,
  created_at TIMESTAMP NULL, updated_at TIMESTAMP NULL,
  INDEX idx_rides_status (status, created_at),
  INDEX idx_rides_guest (guest_id, status),
  INDEX idx_rides_driver (driver_id, status),
  SPATIAL INDEX sp_rides_pickup (pickup),
  FOREIGN KEY (guest_id) REFERENCES guests(id),
  FOREIGN KEY (driver_id) REFERENCES drivers(id),
  FOREIGN KEY (dropoff_barangay_id) REFERENCES barangays(id),
  FOREIGN KEY (dropoff_place_id) REFERENCES places(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE ride_offers (
  id           BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  ride_id      BIGINT UNSIGNED NOT NULL,
  driver_id    BIGINT UNSIGNED NOT NULL,
  distance_km  DECIMAL(6,2) NULL,
  sent_at      TIMESTAMP NOT NULL,
  response     ENUM('pending','accepted','declined','expired','taken') NOT NULL DEFAULT 'pending',
  responded_at TIMESTAMP NULL,
  UNIQUE KEY uq_offer (ride_id, driver_id),
  INDEX idx_offer_driver (driver_id, response),
  FOREIGN KEY (ride_id) REFERENCES rides(id) ON DELETE CASCADE,
  FOREIGN KEY (driver_id) REFERENCES drivers(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- Trip breadcrumb (retention: 90 days)
CREATE TABLE ride_locations (
  id          BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  ride_id     BIGINT UNSIGNED NOT NULL,
  driver_id   BIGINT UNSIGNED NOT NULL,
  location    POINT NOT NULL SRID 4326,
  accuracy    DECIMAL(6,1) NULL,
  speed       DECIMAL(6,2) NULL,
  bearing     DECIMAL(5,1) NULL,
  recorded_at TIMESTAMP(3) NOT NULL,
  INDEX idx_rl (ride_id, recorded_at),
  FOREIGN KEY (ride_id) REFERENCES rides(id) ON DELETE CASCADE,
  FOREIGN KEY (driver_id) REFERENCES drivers(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE ratings (
  id         BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  ride_id    BIGINT UNSIGNED NOT NULL UNIQUE,
  driver_id  BIGINT UNSIGNED NOT NULL,
  guest_id   BIGINT UNSIGNED NOT NULL,
  score      TINYINT UNSIGNED NOT NULL,               -- 1..5
  comment    VARCHAR(500) NULL,
  created_at TIMESTAMP NULL,
  FOREIGN KEY (ride_id) REFERENCES rides(id) ON DELETE CASCADE,
  FOREIGN KEY (driver_id) REFERENCES drivers(id) ON DELETE CASCADE,
  FOREIGN KEY (guest_id) REFERENCES guests(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE reports (
  id           BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  ride_id      BIGINT UNSIGNED NOT NULL,
  reporter     ENUM('guest','driver') NOT NULL,
  type         ENUM('no_show','rude','unsafe','overcharge','other') NOT NULL,
  details      VARCHAR(500) NULL,
  status       ENUM('open','resolved','dismissed') NOT NULL DEFAULT 'open',
  handled_by   BIGINT UNSIGNED NULL,
  created_at TIMESTAMP NULL, updated_at TIMESTAMP NULL,
  FOREIGN KEY (ride_id) REFERENCES rides(id) ON DELETE CASCADE,
  FOREIGN KEY (handled_by) REFERENCES users(id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE sos_alerts (
  id          BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  ride_id     BIGINT UNSIGNED NULL,
  raised_by   ENUM('guest','driver') NOT NULL,
  guest_id    BIGINT UNSIGNED NULL,
  driver_id   BIGINT UNSIGNED NULL,
  location    POINT NOT NULL SRID 4326,
  status      ENUM('open','handled') NOT NULL DEFAULT 'open',
  handled_by  BIGINT UNSIGNED NULL,
  handled_note VARCHAR(500) NULL,
  created_at TIMESTAMP NULL, updated_at TIMESTAMP NULL,
  INDEX idx_sos_status (status, created_at),
  FOREIGN KEY (ride_id) REFERENCES rides(id) ON DELETE SET NULL,
  FOREIGN KEY (handled_by) REFERENCES users(id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ---------- LGU configuration ----------
CREATE TABLE fare_matrix (
  id             INT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  vehicle_type   ENUM('habal_habal','pedicab') NOT NULL,
  base_fare      DECIMAL(8,2) NOT NULL,
  per_km         DECIMAL(8,2) NOT NULL,
  minimum_fare   DECIMAL(8,2) NOT NULL,
  effective_from DATE NOT NULL,
  ordinance_no   VARCHAR(60) NULL,
  approved_by    BIGINT UNSIGNED NULL,
  created_at TIMESTAMP NULL, updated_at TIMESTAMP NULL,
  INDEX idx_fare (vehicle_type, effective_from),
  FOREIGN KEY (approved_by) REFERENCES users(id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE settings (
  `key`      VARCHAR(80) PRIMARY KEY,
  `value`    TEXT NOT NULL,
  updated_by BIGINT UNSIGNED NULL,
  updated_at TIMESTAMP NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- Default settings (admins can change these in the panel)
INSERT INTO settings (`key`,`value`) VALUES
 ('max_passengers_habal_habal','2'),
 ('max_passengers_pedicab','3'),
 ('search_radius_km','3'),
 ('offer_timeout_seconds','20'),
 ('ride_expire_minutes','3'),
 ('driver_locations_retention_days','30'),
 ('ride_locations_retention_days','90'),
 ('require_passenger_otp','false'),
 ('require_lgu_permit','false'),
 ('lgu_hotline','TODO'),
 ('eaj_facebook_url','https://www.facebook.com/eajwebdev');

CREATE TABLE audit_logs (
  id           BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  user_id      BIGINT UNSIGNED NULL,
  action       VARCHAR(80) NOT NULL,                  -- e.g. driver.approved
  subject_type VARCHAR(80) NULL,
  subject_id   BIGINT UNSIGNED NULL,
  changes      JSON NULL,
  ip           VARCHAR(45) NULL,
  created_at TIMESTAMP NULL,
  INDEX idx_audit_subject (subject_type, subject_id),
  FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ---------- Example: nearest available drivers ----------
-- SET @p = ST_GeomFromText('POINT(9.75 123.0)', 4326);  -- lat lng order for SRID 4326 in MySQL 8
-- SELECT d.id, ST_Distance_Sphere(d.location, @p) AS meters
-- FROM drivers d
-- WHERE d.status='approved' AND d.is_online=1 AND d.on_ride=0
--   AND d.vehicle_type='habal_habal' AND d.license_expires_at >= CURDATE()
--   -- ~3 km bounding box (lat±0.027, lng±0.027), uses the spatial index:
--   AND MBRContains(ST_GeomFromText('POLYGON((9.723 122.973, 9.723 123.027, 9.777 123.027, 9.777 122.973, 9.723 122.973))', 4326), d.location)
-- ORDER BY meters LIMIT 5;
