# MabiGo server setup and deployment

Written for whoever sets up and maintains the MabiGo server (EAJ or the LGU's IT staff).

| File | Goes to | Purpose |
| --- | --- | --- |
| `nginx/mabigo.conf` | `/etc/nginx/sites-available/` | HTTPS for `api.` / `admin.`, `wss://ws.` proxy to Reverb with 1-hour timeouts, security headers, gzip, 10 MB uploads |
| `supervisor/mabigo.conf` | `/etc/supervisor/conf.d/` | Reverb, 2 queue workers, scheduler (`schedule:work`, needed for the 5-second dispatch tick) |
| `deploy.sh` | run from your machine/CI on the server | zero-downtime release deploy |
| `backup.sh` | cron on the server | nightly database + documents backup, off-server, 14 days |

## 1. Server

Start with **2 vCPU / 4 GB RAM** (Ubuntu 24.04 LTS); confirm the size with the load test in `tests/load/`.

```bash
sudo apt update && sudo apt install -y nginx mysql-server supervisor git unzip curl rclone
sudo add-apt-repository ppa:ondrej/php -y && sudo apt install -y php8.4-fpm php8.4-cli php8.4-mysql \
  php8.4-mbstring php8.4-xml php8.4-curl php8.4-gd php8.4-intl php8.4-zip php8.4-bcmath php8.4-exif
curl -sS https://getcomposer.org/installer | php && sudo mv composer.phar /usr/local/bin/composer
curl -fsSL https://deb.nodesource.com/setup_22.x | sudo -E bash - && sudo apt install -y nodejs
sudo ufw allow OpenSSH && sudo ufw allow 'Nginx Full' && sudo ufw enable   # MySQL and Reverb stay private
```

- `php.ini` (fpm): `upload_max_filesize = 10M`, `post_max_size = 12M`, `memory_limit = 256M`, `date.timezone = Asia/Manila`.
- MySQL: create database `mabigo` (utf8mb4_unicode_ci) and a user with access to it only; put the
  credentials in `/var/www/mabigo-api/shared/.env`.
- Folders: `/var/www/mabigo-api/{releases,shared/storage}`; copy `storage/` skeleton into `shared/storage`
  on first deploy; owner `www-data`.

## 2. Production `.env` (shared/.env)

Start from `.env.example`, then set: `APP_ENV=production`, `APP_DEBUG=false`, `APP_URL=https://admin.example.ph`,
`SESSION_SECURE_COOKIE=true`, `LOG_CHANNEL=daily`, `LOG_LEVEL=warning`, database credentials, Reverb values (below), `SMS_DRIVER=semaphore`
+ `SMS_API_KEY`, `GOOGLE_MAPS_JS_KEY` (restricted to the admin domain), `FIREBASE_CREDENTIALS` pointing to the
service-account JSON in `shared/storage/app/private/`, `ADMIN_EMAIL` / `ADMIN_PASSWORD` for the first super admin
(remove the password from `.env` after seeding), `MABIGO_SERVICE_AREA` with the confirmed Mabinay bounds.

Then once: `php artisan key:generate`, `php artisan migrate --force`, `php artisan db:seed --force`
(production skips demo data), and fill the real barangays, fares and hotline in the admin panel.

## 3. TLS for old phones

Android 6/7 do not trust Let's Encrypt since September 2024 (brief section 4). Buy a certificate from a CA in the
Android 6 trust store (e.g. **Sectigo**) covering the main domain, `www.`, `api.`, `admin.` and `ws.`, install the full chain, and test
HTTPS **and** WSS from an Android 6 phone before the pilot.

## 4. Reverb

```dotenv
BROADCAST_CONNECTION=reverb
REVERB_APP_ID=...        REVERB_APP_KEY=...        REVERB_APP_SECRET=...     # random, generated once
REVERB_HOST=ws.example.ph
REVERB_PORT=443
REVERB_SCHEME=https
REVERB_SERVER_HOST=127.0.0.1
REVERB_SERVER_PORT=8080
```

`REVERB_APP_KEY` also goes into the Android apps' `local.properties` (`REVERB_RELEASE_APP_KEY`, host `ws.example.ph`).
Reverb keeps one socket per phone: Supervisor sets `minfds=10000`; raise `worker_connections` in `nginx.conf`
(e.g. 4096) for more than ~1000 phones. If Reverb stops, the API keeps saving locations and the apps switch to
polling automatically; broadcasting resumes within 30 s of Reverb coming back.

**Scaling later:** `REVERB_SCALING_ENABLED=true` + a shared Redis (`REDIS_HOST`) lets several Reverb servers
relay to each other. One server is enough for Mabinay.

## 5. Deploying

```bash
bash deploy/deploy.sh main      # clones github.com/eajwebdev/mabigo, uses its mabigo-api/ folder
```

Clones a new release, installs, builds assets, migrates, caches config/routes/views, switches the `current`
symlink atomically, reloads PHP-FPM, restarts queue workers, Reverb and the scheduler, and checks `/health`.
Roll back by pointing `current` at the previous folder in `releases/` and reloading.

After every deploy run `php artisan mabigo:preflight`; it lists what still blocks public use (go-live steps:
`docs/release/go-live.md`). Published APKs live in `shared/storage/app/apks` and survive deploys.

## 6. Backups (test the restore!)

```bash
sudo cp deploy/backup.sh /usr/local/bin/mabigo-backup && sudo chmod +x /usr/local/bin/mabigo-backup
rclone config            # create the "mabigo-backup" remote (LGU-owned storage)
sudo crontab -e          # 15 2 * * * /usr/local/bin/mabigo-backup >> /var/log/mabigo-backup.log 2>&1
```

Restore test (do it before go-live and every 3 months, on a spare server or database):

```bash
rclone copy mabigo-backup:mabigo/db/db-YYYYMMDD-HHMM.sql.gz .
gunzip -c db-YYYYMMDD-HHMM.sql.gz | mysql mabigo_restore_test
rclone copy mabigo-backup:mabigo/documents/documents-YYYYMMDD-HHMM.tar.gz . && tar -tzf documents-*.tar.gz | head
```

## 7. Monitoring

- **Uptime:** add `https://api.example.ph/api/v1/health/deep` (503 when MySQL, the scheduler or the queue stops) to an uptime monitor (e.g. UptimeRobot or
  Healthchecks.io) with SMS/email alerts to EAJ and the LGU IT contact. Also monitor `wss://ws.example.ph`
  (TCP/HTTPS check on port 443).
- **Logs:** `LOG_CHANNEL=daily` keeps 14 days of `storage/logs/laravel-*.log`; Supervisor rotates
  reverb/queue/scheduler logs (`*_logfile_maxbytes`).
- **Errors:** optional error tracking (e.g. Sentry: `composer require sentry/sentry-laravel`, set `SENTRY_LARAVEL_DSN`).
- **Queue:** `php artisan queue:failed` should stay empty; failed SMS/push jobs show there.
