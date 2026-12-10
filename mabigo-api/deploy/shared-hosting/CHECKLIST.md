# MabiGo launch checklist: Hostinger pilot

Tick every box from top to bottom. Each step needs the one before it.
Details for each step are in `README.md` (same folder). The full public launch list is
`docs/release/go-live.md`.

Never put passwords or keys in chat, email or git. Type them on the server only.

## A. Before you start (accounts and information)

- [ ] Hostinger plan with **SSH access** (Premium, Business or Cloud)
- [ ] Semaphore account (semaphore.co) with credits loaded; API key ready
- [ ] Firebase project created; service-account JSON downloaded; `google-services.json` in both apps
- [ ] Release keystore `mabigo-release.jks` + `keystore.properties` exist and are backed up in 2 places
- [ ] From the LGU: SOS hotline number, approved fares, barangay list
- [ ] Optional: Google Maps JS key (admin map), Google sign-in client id

## B. Server setup (hPanel)

- [ ] Subdomain `mabigo.lgu-mabinay.com` created
- [ ] PHP 8.4 selected; extensions `intl zip gd exif bcmath fileinfo pdo_mysql mbstring` on
- [ ] Free SSL installed; `https://mabigo.lgu-mabinay.com` opens with no warning
- [ ] Database + user created (password typed only in hPanel and `.env`)

## C. Install from GitHub (SSH)

- [ ] Private repository: server deploy key added in GitHub (README section 4)
- [ ] `cd ~ && git clone https://github.com/eajwebdev/mabigo.git mabigo` (home folder, NOT public_html)
- [ ] `bash ~/mabigo/mabigo-api/deploy/shared-hosting/install.sh ~/domains/lgu-mabinay.com/public_html/mabigo`
      (first run creates `.env` and stops)
- [ ] Every `<-- FILL IN` value filled in with `nano ~/mabigo/mabigo-api/.env`
- [ ] Same `install.sh` command run again: it ends with "MabiGo is installed"
- [ ] Firebase JSON uploaded to `~/mabigo/mabigo-api/storage/app/private/firebase-service-account.json`
- [ ] `ADMIN_PASSWORD` value erased from `.env` after the first login, then `php artisan config:cache`
- [ ] Landing page opens; admin login works at `/admin`

Updates later: `cd ~/mabigo && git pull && bash mabigo-api/deploy/shared-hosting/install.sh`

## D. Cron job (without it, bookings and SMS do not work)

- [ ] hPanel → Cron Jobs, every minute:
  the exact line `install.sh` printed at the end, like
  `/usr/bin/php /home/uXXXXXXX/mabigo/mabigo-api/artisan schedule:run >> /dev/null 2>&1`
- [ ] Wait 2 minutes, run `cd ~/mabigo/mabigo-api && php artisan mabigo:preflight`
- [ ] Preflight shows OK for: Production mode, Debug off, App key, HTTPS, Secure cookie,
      Super admin, No demo drivers, Database, **Scheduler**, **Queue worker**, Storage, SMS gateway, FCM
- [ ] Expected FAIL on shared hosting (fine for the pilot): Realtime (Reverb), Realtime over TLS

## E. Admin settings (in the browser, `/admin`)

- [ ] Settings: LGU SOS hotline, fares, service area
- [ ] Barangays loaded
- [ ] Accounts created for LGU staff who approve drivers
- [ ] Preflight "Official LGU data" items all OK (or written down as pending with the LGU)

## F. Build and publish the apps (developer PC)

- [ ] `mabigo-android/local.properties`:
  `MABIGO_RELEASE_API_BASE_URL=https://mabigo.lgu-mabinay.com/api/v1/` and `REVERB_RELEASE_APP_KEY=` (empty)
- [ ] `versionCode` / `versionName` raised in both apps
- [ ] `./gradlew testDebugUnitTest :app-passenger:assembleRelease :app-driver:assembleRelease` passes
- [ ] hPanel → PHP Configuration: `upload_max_filesize` and `post_max_size` at least 64M
      (`public/.user.ini` asks for 150M; hPanel may cap it)
- [ ] **Admin → App Updates**: upload `app-passenger-release.apk` (app MabiGo) and
      `app-driver-release.apk` (app MabiGo Driver). The version is read from the file.
      Leave "Users must update" on unless it is a tiny change.
      (Command-line alternative: `php artisan mabigo:publish-apk passenger <file>`.)
- [ ] Download buttons appear on the landing page with the new version

### Every later app update
1. Raise `versionCode` and `versionName` in both `build.gradle.kts`, rebuild the release APKs.
2. Admin → App Updates → upload. Old versions stay in the list (download, withdraw, restore).
3. Phones with an older version show "Update required" the next time the app is opened
   or brought to the front, and the server refuses their requests until they update.
4. A bad build? Click **Withdraw**: the previous version becomes the download again.

## G. Test on real phones (Android 8 or newer on shared hosting)

- [ ] Both apps install from the landing page
- [ ] Driver registers; SMS code arrives (Globe, Smart, DITO)
- [ ] Admin approves the driver; driver goes online
- [ ] Passenger books; driver gets the offer (also with the app in the background)
- [ ] Full ride: accept → arrive → start → complete → rate
- [ ] Map updates within about 10 seconds on both phones and in the admin Live Map
- [ ] SOS shows in the admin panel with the alarm, and the hotline gets the SMS
- [ ] Driver stays tracked 30 minutes with the screen off
- [ ] Turn mobile data off for 2 minutes during a trip, then on: the ride continues

## H. Keep it safe

- [ ] Database backup: hPanel → Backups enabled (or a daily `mysqldump` cron)
- [ ] Keystore and `.env` copies stored safely off the server
- [ ] Someone checks `storage/logs/` weekly during the pilot

When everything above is ticked, the pilot can start. Before a public launch, move to a VPS
(Reverb, Android 6 support) and finish `docs/release/go-live.md`.
