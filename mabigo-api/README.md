# MabiGo API

Backend, real-time server and admin panel for **MabiGo**, the habal-habal & pedicab
booking app of the **Municipality of Mabinay, Negros Oriental**.

A project of the LGU of Mabinay, an initiative of the Municipal Mayor. Developed by
**[EAJ Web Development Services](https://www.facebook.com/eajwebdev)**.

| Part | Tech |
| --- | --- |
| REST API (`/api/v1`) | Laravel 12, Sanctum tokens |
| Real time | Laravel Reverb (Pusher protocol), private channels |
| Admin panel | Livewire 3 + Tailwind CSS 4, Poppins |
| Jobs | Database queue |
| Push / images | kreait/laravel-firebase (FCM), Intervention Image |
| Tests | Pest 4 on MySQL 8 |

## Requirements

- PHP **8.3+** with `bcmath curl exif fileinfo gd intl mbstring openssl pdo_mysql sodium zip`
- Composer 2
- MySQL **8** (not MariaDB: spatial `POINT` columns with SRID 4326 are used)
- Node.js 20+ and npm

## Local setup

```bash
composer install
npm install
cp .env.example .env          # Windows PowerShell: Copy-Item .env.example .env
php artisan key:generate
```

Edit `.env`:

- `DB_PORT`, `DB_USERNAME`, `DB_PASSWORD`: your MySQL user
- `REVERB_APP_ID`, `REVERB_APP_KEY`, `REVERB_APP_SECRET`: any random values, e.g. from
  `php -r "echo random_int(100000,999999), ' ', bin2hex(random_bytes(10)), ' ', bin2hex(random_bytes(10));"`
- `ADMIN_EMAIL`, `ADMIN_PASSWORD`: first admin account (used from Prompt 04)

Create the databases (as MySQL root), then migrate:

```sql
CREATE DATABASE mabigo CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE DATABASE mabigo_test CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
```

```bash
php artisan migrate
php artisan storage:link
npm run build                 # or: npm run dev while editing the admin panel
```

## Run it (4 terminals)

```bash
php artisan serve             # http://localhost:8000  (admin at /admin)
php artisan reverb:start      # WebSocket server on :8080
php artisan queue:work        # background jobs (SMS, push, broadcasts)
php artisan schedule:work     # daily license check, retention, stale drivers
```

Check: `GET http://localhost:8000/api/v1/health` returns `{"status":"ok","time":"..."}`.

First admin: set `ADMIN_EMAIL` and `ADMIN_PASSWORD` in `.env`, then `php artisan db:seed --class=SuperAdminSeeder`.
`php artisan migrate:fresh --seed` also adds demo drivers and rides when `APP_ENV=local`.

### Try the Live Map without phones

```bash
php artisan mabigo:simulate-drivers          # 10 fake drivers move around Mabinay (Ctrl+C to stop)
php artisan mabigo:simulate-drivers --stop   # set them offline
```

Maps use Google Maps when `GOOGLE_MAPS_JS_KEY` is set; without a key the admin panel falls back to
OpenStreetMap so it still works during development.

## Tests

```bash
php artisan test
```

Feature tests use the `mabigo_test` database (see `phpunit.xml`); your `.env` MySQL user
needs access to it. GitHub Actions runs the same suite on every push
(`.github/workflows/tests.yml`).

## Conventions

- **API routes** live in `routes/api_v1.php` and are served under `/api/v1`.
- **API errors** are always JSON:
  `{ "message": "...", "errors": { "field": ["..."] }, "code": "SNAKE_CASE_CODE" }`.
  Throw `App\Exceptions\ApiException` for business-rule errors, e.g.
  `throw new ApiException('Driver is not approved yet.', 'DRIVER_NOT_APPROVED', 403);`
- **Driver documents** (license, selfie, OR/CR) go on the private `documents` disk
  (`storage/app/documents`, never under `public/`). Admins open them through a short-lived
  signed URL: `App\Support\DocumentUrl::temporary($path)`.
- **Public disk** (`storage/app/public`, via `storage:link`) is only for driver profile thumbnails.
- **Defaults** (max passengers, search radius, offer timeout, retention, LGU toggles) are in
  `config/mabigo.php`; admins override them in the `settings` table later.
- **EAJ credit**: use `<x-eaj-credit />` (or `variant="dark"` on navy). It always opens
  `config('mabigo.eaj_facebook_url')` in a new tab.
- Never commit `.env` or any credentials file.
