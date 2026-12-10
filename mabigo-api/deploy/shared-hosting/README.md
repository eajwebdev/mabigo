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

## 1. How the code gets to the server

The server installs straight from GitHub with `git clone`. Everything it needs is in the repository:

- `deploy/shared-hosting/install.sh` installs on the first run and updates on every later run.
- `deploy/shared-hosting/public-build/` holds the admin and landing page CSS/JS, built on the developer PC
  (the server has no Node.js). After changing anything under `resources/`, run
  `bash deploy/shared-hosting/build-assets.sh` in `mabigo-api` and commit the folder with the change.
  `install.sh` warns when the committed build is older than the code.
- `deploy/shared-hosting/env.production.example` is the production `.env` template (no secrets in it).

The clone goes in your **home folder, not in `public_html`**. Only `mabigo-api/public/` is linked into the
web folder, so `.env`, the source and the Android project can never be downloaded.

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

## 4. Install (SSH)

If the GitHub repository is private, first give the server read access: run `ssh-keygen -t ed25519` on the
server, add `~/.ssh/id_ed25519.pub` in GitHub under the repository's **Settings → Deploy keys**
(read-only), and clone with `git@github.com:eajwebdev/mabigo.git` instead of the https address.

```bash
cd ~
git clone https://github.com/eajwebdev/mabigo.git mabigo
bash ~/mabigo/mabigo-api/deploy/shared-hosting/install.sh ~/domains/lgu-mabinay.com/public_html/mabigo
```

The first run creates `~/mabigo/mabigo-api/.env` from the template and stops. Fill in the values from
section 5 (`nano ~/mabigo/mabigo-api/.env`), then run the **same command again**. It then:

1. finds PHP 8.3 or newer (or set it: `PHP=/opt/alt/php84/usr/bin/php bash ...install.sh ...`),
2. installs the PHP packages without dev tools, creates `APP_KEY`,
3. copies the prebuilt CSS/JS to `public/build`,
4. creates the tables; on the first install only, adds the settings, barangays, fares and the super admin
   (later runs never re-seed, so the LGU's own data is kept),
5. links storage, caches config/routes/views, restarts the queue worker,
6. moves hPanel's placeholder folder `public_html/mabigo` aside and links it to `~/mabigo/mabigo-api/public`.
   It refuses to touch `public_html` itself or a folder that holds other files.

Open https://mabigo.lgu-mabinay.com: you should see the MabiGo landing page. The admin is at `/admin`.

## 5. `.env` values for shared hosting

Fill these in on the server (`nano ~/mabigo/mabigo-api/.env`). Leave every other line as it is.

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
/usr/bin/php /home/uXXXXXXX/mabigo/mabigo-api/artisan schedule:run >> /dev/null 2>&1
```

`install.sh` prints this line with the right PHP path and home folder at the end. This runs the booking
dispatcher every 5 seconds and the queue worker (SMS). Check it after 2 minutes:

```bash
cd ~/mabigo/mabigo-api && php artisan mabigo:preflight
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
cd ~/mabigo/mabigo-api
php artisan mabigo:publish-apk passenger ~/apk-upload/app-passenger-release.apk 0.9.0
php artisan mabigo:publish-apk driver    ~/apk-upload/app-driver-release.apk    0.9.0
```

The command refuses debug-signed, unsigned, wrong-app or wrong-server builds. The landing page shows the
download buttons as soon as it succeeds.

## 8. Updating later

On the developer PC: commit and push (with `public-build/` rebuilt if anything under `resources/` changed).
On the server:

```bash
cd ~/mabigo && git pull && bash mabigo-api/deploy/shared-hosting/install.sh
```

The site shows a short maintenance page while it updates (the apps retry by themselves). `.env`,
uploads and published APKs live in ignored folders, so `git pull` never touches them.

Never edit files on the server: `git pull` would refuse to run. Make the change on the PC and push it.

No SSH or git on the plan? `bash deploy/shared-hosting/build-bundle.sh` on the PC still makes an
all-in-one zip; unzip it to `~/mabigo/mabigo-api` and run `install.sh` the same way.

Published APKs live in `storage/app/apks` and move with `storage/`. Every app update must be signed with the
**same keystore**; keep `mabigo-release.jks` and `keystore.properties` backed up in two safe places.
