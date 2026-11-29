# MabiGo Build Kit

Habal-habal & Pedicab booking app for the **Municipality of Mabinay, Negros Oriental**.
Developed by **EAJ Web Development Services**: https://www.facebook.com/eajwebdev

## What's inside

```
MabiGo-Build-Kit/
├─ README.md                    <- you are here
├─ 00-PROJECT-BRIEF.md          <- master rules; the AI agent reads this before EVERY prompt
├─ prompts/                     <- 12 build prompts, run in order
│  ├─ 01-backend-setup.md
│  ├─ 02-backend-database.md
│  ├─ 03-backend-guest-and-driver-auth.md
│  ├─ 04-admin-panel.md
│  ├─ 05-backend-rides-realtime-tracking.md
│  ├─ 06-android-foundation.md
│  ├─ 07-android-passenger-app.md
│  ├─ 08-android-driver-app.md
│  ├─ 09-realtime-tracking-hardening.md
│  ├─ 10-safety-polish-older-phones.md
│  ├─ 11-field-pilot-mabinay.md
│  └─ 12-deployment-release-handover.md
├─ assets/
│  ├─ mabigo/                   <- full MabiGo logo kit (SVG, PNG, Android icons, favicon, brand sheet)
│  └─ eaj/                      <- EAJ Web Development Services logos
├─ starter/
│  ├─ backend/schema-reference.sql   <- MySQL 8 reference schema (all tables)
│  ├─ backend/.env.example           <- Laravel environment keys
│  ├─ android/PoweredByEAJ.kt        <- EAJ footer + About card, tap opens the Facebook page
│  ├─ android/AndroidManifest-driver-snippet.xml  <- driver permissions + tracking service
│  └─ android/local.properties.example
└─ docs/prototype/mabigo-prototype.html   <- clickable UI reference (open in a browser)
```

## The rules this kit builds in

| Rule | Where it is enforced |
| --- | --- |
| **Passengers don't register.** Name + mobile number once, then book. | Brief 3.1 · Prompts 03, 07 |
| **Drivers must be legit:** phone OTP, **driver's license (front, back, selfie holding it)**, vehicle + plate photo, OR/CR, then **admin approval** before they can go online | Brief 3.2 · Prompts 03, 04, 08 |
| License expiry warnings and **auto-suspend** on expiry | Prompts 04, 05, 08 |
| **Every online driver is tracked**; admin Live Map, **follow a specific driver**, history replay per driver per day | Brief 3.3 · Prompts 04, 05, 08, 09 |
| Grab-style booking: auto location, pickup details, drop-off, number of passengers | Brief 3.4 · Prompt 07 |
| **EAJ logo everywhere; tapping it opens https://www.facebook.com/eajwebdev** | Brief 7 · Prompts 01, 04, 06, 07, 08 · `starter/android/PoweredByEAJ.kt` |
| Works on **Android 6.0+** and cheap phones | Brief 4 · Prompts 06, 10 |

## How to use the prompts

1. Create two folders: `mabigo-api` (open in **VS Code**) and `mabigo-android` (open in **Android Studio**).
2. Copy this whole kit into a `_kit/` folder next to them so the AI agent can read the brief, assets and starter files.
3. For each prompt, in order, tell your AI coding agent:
   > Read `_kit/00-PROJECT-BRIEF.md`, then do `_kit/prompts/0X-....md`. Use files from `_kit/assets` and `_kit/starter` where the prompt says. Stop when the acceptance checklist passes and make the git commit + tag.
4. Check the acceptance checklist yourself before moving to the next prompt.
5. Prompts 01–05 are backend (VS Code), 06–10 are Android (Android Studio), 11–12 are pilot and release.

## Get these from the LGU before Prompt 11 (placeholders until then)

- [ ] Official barangay list with center coordinates
- [ ] Approved fare matrix + ordinance number
- [ ] Max passengers per habal-habal and per pedicab
- [ ] LGU hotline number for SOS
- [ ] Which office approves drivers; admin staff names
- [ ] Whether an LGU permit/franchise is required for drivers (`require_lgu_permit`)
- [ ] Whether pedicab drivers also need a driver's license (the kit **requires it for all drivers**; change in Brief 3.2 if the LGU decides otherwise)
- [ ] Who hosts and pays for the server and SMS; whose Google Play account publishes
- [ ] MOA: EAJ credit placements, source ownership, data privacy roles

## Notes

- The schema in `starter/backend/schema-reference.sql` is a reference for Prompt 02; it was not run against a live MySQL server. The agent turns it into Laravel migrations and tests them.
- `assets/eaj/eaj-mark-on-dark.png` is for navy/dark backgrounds; `eaj-mark-on-light.png` is for white backgrounds.
- Fonts: Poppins (SIL Open Font License, free on Google Fonts).
