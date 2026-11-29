# Prompt 01: Backend setup (Laravel 12 + MySQL + Reverb)

**Tool:** VS Code + your AI coding agent, inside the `mabigo-api/` folder.
**Before you start:** read `00-PROJECT-BRIEF.md`.

## Goal
Create the `mabigo-api` Laravel 12 project with MySQL 8, Sanctum, Reverb, queues and a clean folder structure, ready for the next prompts.

## Tasks
1. Create a new Laravel 12 project `mabigo-api` (PHP 8.3+).
2. Configure MySQL 8 (`DB_CONNECTION=mysql`, `utf8mb4_unicode_ci`). Copy env keys from `starter/backend/.env.example`.
3. Install and configure:
   - Laravel Sanctum (API tokens for drivers, guests and admins)
   - Laravel Reverb (`php artisan install:broadcasting`), `BROADCAST_CONNECTION=reverb`
   - Queue driver `database` (switch to Redis later if needed)
   - Livewire 3 + Tailwind CSS for the admin panel
   - `kreait/laravel-firebase` (or an equivalent maintained package) for FCM
   - `intervention/image` for resizing uploaded photos
4. API versioning: all API routes under `/api/v1`. Create `routes/api_v1.php` and register it.
5. JSON error format for every API error: `{ "message": "...", "errors": { field: [..] }, "code": "SNAKE_CASE_CODE" }`.
6. Storage: private disk `documents` (driver license, OR/CR, selfie) that is **never** publicly accessible; files served to admins only through a signed, authenticated route. Public disk only for driver profile thumbnails.
7. Brand the admin layout: Poppins font, colors from the brief, MabiGo logo from `assets/mabigo/svg/mabigo-logo-horizontal-notag.svg`, favicon set from `assets/mabigo/web/`.
8. Add the **EAJ footer** Blade component `<x-eaj-credit />`: EAJ mark (`assets/eaj/eaj-mark-on-light.png`) + "Powered by EAJ Web Development Services", wrapped in `<a href="https://www.facebook.com/eajwebdev" target="_blank" rel="noopener">`. Put the URL in `config/mabigo.php` as `eaj_facebook_url`.
9. Create `config/mabigo.php` for defaults that admins can override in the `settings` table later (max passengers per vehicle type, search radius, offer timeout, retention days, `require_passenger_otp`, `require_lgu_permit`).
10. Health check endpoint `GET /api/v1/health` → `{ "status": "ok", "time": ISO8601 }`.
11. Set up Pest (or PHPUnit) and a GitHub Actions workflow running tests on push.
12. README with local setup steps (composer install, migrate, `php artisan reverb:start`, `queue:work`).

## Acceptance checklist
- [ ] `php artisan serve` + `php artisan reverb:start` + `php artisan queue:work` all run without errors
- [ ] `GET /api/v1/health` returns 200
- [ ] Admin layout shows the MabiGo logo, and the EAJ footer opens the Facebook page in a new tab
- [ ] Documents disk is outside `public/`
- [ ] Tests pass in CI

## Commit
`chore(api): scaffold laravel 12, sanctum, reverb, livewire, eaj credit` → tag `v0.1-api-setup`
