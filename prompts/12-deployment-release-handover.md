# Prompt 12: Deployment, Play Store release and LGU handover

## Server
1. VPS (2 vCPU / 4 GB RAM to start; size from the Prompt 09 load test). Ubuntu 24.04 LTS or CentOS Stream 9.
2. Nginx, PHP-FPM 8.3+, MySQL 8, Supervisor (`queue:work`, `reverb:start`, scheduler via cron), Redis optional.
3. **TLS certificate trusted by Android 6/7** (not Let's Encrypt), for `api.`, `ws.` and `admin.` subdomains.
4. Nginx `wss://` proxy to Reverb; HTTP/2; gzip; security headers; upload limit 10 MB.
5. Nightly `mysqldump` + `documents` disk backup to off-server storage, 14-day retention; test a restore.
6. Uptime monitoring (health endpoint) with SMS/email alerts; Laravel log rotation; error tracking.
7. Deployment script (zero-downtime: `git pull`, `composer install --no-dev`, `migrate --force`, `config:cache`, `route:cache`, `queue:restart`, Reverb restart).

## Google Play
8. Two listings: **MabiGo** and **MabiGo Driver**. Developer/publisher as agreed in the MOA (EAJ or LGU account).
9. Store assets from `assets/mabigo/` (icon 512, feature graphic built from the brand colors, screenshots from a real phone).
10. Description includes: "Developed by EAJ Web Development Services for the LGU of Mabinay. facebook.com/eajwebdev".
11. Driver app: complete the **foreground service (location) declaration** with a short video showing the driver tapping Go Online, and the background location declaration if requested on Android 10+. Data safety form: location, phone number, photos (driver documents), retention periods from the brief.
12. Release with internal testing → closed testing (pilot drivers) → production.

## Handover to the LGU
13. Admin manual (PDF/Doc): approving drivers, live map, history, SOS, fares, settings, blocking.
14. Driver guide (1 page, Binisaya + English): how to register, what photos are needed, how to go online.
15. Passenger poster/tarpaulin with QR code to the Play Store link (use `assets/mabigo/svg/mabigo-logo-stacked.svg`) and the EAJ credit.
16. MOA items: EAJ credit placements stay, source ownership, hosting/SMS payer, maintenance terms, data privacy responsibilities (LGU as personal information controller).

## Commit
`release: v1.0.0 production` → tag `v1.0.0`
