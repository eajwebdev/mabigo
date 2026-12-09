# MabiGo on Hostinger shared hosting (pilot)

Written for whoever puts MabiGo online at **https://mabigo.lgu-mabinay.com** on a Hostinger
web hosting plan (hPanel). For the full production setup on a VPS, see `../README.md`.

## What is different from the VPS setup

| | VPS (`../README.md`) | Shared hosting (this guide) |
| --- | --- | --- |
| Live updates | Reverb WebSocket, instant | Apps and admin pages refresh by polling every 5 to 10 s |
| Queue worker | Supervisor | Started every minute by the cron scheduler (`MABIGO_QUEUE_VIA_SCHEDULER=true`) |
| Database | MySQL 8 | MariaDB or MySQL (both work) |
| TLS | Sectigo certificate (Android 6 and newer) | Free Let's Encrypt from hPanel: **Android 8 and newer phones only** |

This is good for a pilot with the Mayor, LGU staff and a few test drivers. Before opening it to the
public, move to a VPS and finish `docs/release/go-live.md`.

Your plan needs **SSH access** (Premium, Business or Cloud plans).

## 1. Build the upload bundle (on the developer PC)

```bash
cd mabigo-api
bash deploy/shared-hosting/build-bundle.sh        # writes ../../mabigo-release/mabigo-api-<date>.zip
```

The release APKs come from `mabigo-android` (see section 7).

## 2. Subdomain, PHP and SSL (hPanel)

1. **Domains → Subdomains**: create `mabigo` under `lgu-mabinay.com`. Note its folder, usually
   `domains/lgu-mabinay.com/public_html/mabigo`.
2. **Advanced → PHP Configuration** for the site: PHP **8.4** (8.3 also works). Under *PHP extensions*, make sure
   `intl`, `zip`, `gd`, `exif`, `bcmath`, `fileinfo`, `pdo_mysql` and `mbstring` are on.
3. **Security → SSL**: install the free SSL certificate for `mabigo.lgu-mabinay.com`.
   Wait until `https://mabigo.lgu-mabinay.com` opens without a warning (DNS can take up to an hour).
4. **Advanced → SSH Access**: enable it and note the command (`ssh -p 65002 uXXXXXXX@...`).

## 3. Database (hPanel)

**Databases → Management**: create a database and a user, for example `uXXXXXXX_mabigo`. You type the password
here and later in `.env` on the server only. Never send it in chat or email.

## 4. Upload and install (SSH)

Upload the zip to your home folder with **Files → File Manager** (or `scp -P 65002`), then:

```bash
cd ~
unzip -q mabigo-api-*.zip -d mabigo-api
cd mabigo-api
php -v                                  # must say 8.3 or 8.4; if not, use /opt/alt/php84/usr/bin/php
cp .env.example .env
nano .env                               # fill in the values from section 5
php artisan key:generate --force
php artisan migrate --force
php artisan db:seed --force             # creates the super admin from ADMIN_EMAIL / ADMIN_PASSWORD
php artisan storage:link
php artisan config:cache && php artisan route:cache && php artisan view:cache
chmod -R 775 storage bootstrap/cache
```

Point the subdomain at Laravel's `public/` folder (use the folder you noted in step 2.1):

```bash
ls ~/domains/lgu-mabinay.com/public_html/          # the mabigo folder should be here
rm -rf ~/domains/lgu-mabinay.com/public_html/mabigo
ln -s ~/mabigo-api/public ~/domains/lgu-mabinay.com/public_html/mabigo
```

Open https://mabigo.lgu-mabinay.com: you should see the MabiGo landing page. The admin is at `/admin`.

## 5. `.env` values for shared hosting

Fill these in on the server (`nano ~/mabigo-api/.env`). Leave every other line as it is.

```dotenv
APP_NAME=MabiGo
APP_ENV=production
APP_DEBUG=false
APP_URL=https://mabigo.lgu-mabinay.com

LOG_CHANNEL=daily
LOG_LEVEL=warning

DB_CONNECTION=mariadb          # use mysql if hPanel's phpMyAdmin says the server is MySQL
DB_HOST=localhost
DB_PORT=3306
DB_DATABASE=uXXXXXXX_mabigo
DB_USERNAME=uXXXXXXX_mabigo
DB_PASSWORD=                   # the database password you chose in hPanel

SESSION_SECURE_COOKIE=true
QUEUE_CONNECTION=database
MABIGO_QUEUE_VIA_SCHEDULER=true

BROADCAST_CONNECTION=null      # no Reverb on shared hosting: apps and admin poll instead
REVERB_APP_KEY=
REVERB_APP_ID=
REVERB_APP_SECRET=

SMS_DRIVER=semaphore           # drivers get their login code by SMS; needs SMS_API_KEY
SMS_API_KEY=                   # from semaphore.co (load credits first). With SMS_DRIVER=log the
                               # codes only appear in storage/logs/laravel-*.log on the server.
SMS_SENDER_NAME=               # empty = Semaphore's default sender; MABIGO once Semaphore approves it

ADMIN_EMAIL=                   # your admin login
ADMIN_PASSWORD=                # remove this line's value again after db:seed
```

After any change to `.env`: `php artisan config:cache`.

## 6. Cron job (hPanel → Advanced → Cron Jobs)

Add one job that runs **every minute** (Custom: `* * * * *`):

```
/usr/bin/php /home/uXXXXXXX/mabigo-api/artisan schedule:run >> /dev/null 2>&1
```

Use the PHP path from `which php` and your real home folder (`echo ~`). This runs the booking
dispatcher every 5 seconds and the queue worker (SMS). Check it after 2 minutes:

```bash
php artisan mabigo:preflight
```

`Scheduler` and `Queue worker` must show OK. For the pilot these FAILs are expected:
Realtime (Reverb), Realtime over TLS, Push notifications (FCM), and the Official LGU data items.

## 7. Publish the apps (download buttons)

On the developer PC, with `mabigo-android/local.properties` pointing at the server
(`MABIGO_RELEASE_API_BASE_URL=https://mabigo.lgu-mabinay.com/api/v1/`, `REVERB_RELEASE_APP_KEY=` empty)
and `keystore.properties` in place:

```bash
cd mabigo-android
./gradlew :app-passenger:assembleRelease :app-driver:assembleRelease
```

Upload both APKs to `~/apk-upload/` on the server, then:

```bash
cd ~/mabigo-api
php artisan mabigo:publish-apk passenger ~/apk-upload/app-passenger-release.apk 0.9.0
php artisan mabigo:publish-apk driver    ~/apk-upload/app-driver-release.apk    0.9.0
```

The command refuses debug-signed, unsigned, wrong-app or wrong-server builds. The landing page shows the
download buttons as soon as it succeeds.

## 8. Updating later

1. Build a new bundle (section 1).
2. On the server, unzip it to `~/mabigo-api-new`.
3. Copy over `.env` and `storage/`:
   `cp ~/mabigo-api/.env ~/mabigo-api-new/ && rm -rf ~/mabigo-api-new/storage && cp -a ~/mabigo-api/storage ~/mabigo-api-new/`
4. Swap the folders: `mv ~/mabigo-api ~/mabigo-api-old && mv ~/mabigo-api-new ~/mabigo-api`.
5. Rebuild the caches:
   `cd ~/mabigo-api && php artisan migrate --force && php artisan config:cache && php artisan route:cache && php artisan view:cache`.

Published APKs live in `storage/app/apks` and move with `storage/`. Every app update must be signed with the
**same keystore**; keep `mabigo-release.jks` and `keystore.properties` backed up in two safe places.
