# MabiGo field pilot (Prompt 11)

For the EAJ team and the LGU office running the 2-week pilot in Mabinay.

## Before the pilot: data from the LGU

| Item | Where it goes | Status |
| --- | --- | --- |
| Official barangay list + center coordinates (CSV `name,lat,lng`) | `php artisan mabigo:import-barangays file.csv` (try `--dry-run` first) | ☐ |
| Common landmarks / drop-off places | Admin → Settings → Places (map pin) | ☐ |
| Approved fare matrix + ordinance number | Admin → Fare Matrix (delete the `TODO` rows) | ☐ |
| Max passengers per habal-habal and per pedicab | Admin → Settings | ☐ |
| LGU hotline for SOS | Admin → Settings → LGU hotline | ☐ |
| Mabinay service-area bounds (south,west,north,east) | `.env` `MABIGO_SERVICE_AREA` | ☐ |
| Office that approves drivers + staff names/emails | Admin → Admins (super admin creates accounts) | ☐ |
| Is an LGU permit/franchise required? | Admin → Settings → Require LGU permit | ☐ |
| Do pedicab drivers need a license? (kit requires it for all) | Brief 3.2 → code change if the LGU decides otherwise | ☐ |
| Data Protection Officer contact | `/privacy` page (`resources/views/legal/privacy.blade.php`) | ☐ |

Then: production server + Android-6-trusted certificate (`deploy/README.md`), SMS gateway account
(`SMS_DRIVER=semaphore`), Firebase project (`google-services.json` in both apps), optional Google sign-in.

## Train LGU staff (1 hour)

1. Sign in, change password.
2. Driver Approvals: open a driver, zoom/rotate each photo, compare with the typed details, accept or reject
   each photo with a reason, then Approve / Ask to resubmit / Reject.
3. Live Map: filters, tap a driver, Follow. Driver History: pick a driver + date, Play, red gaps, Export CSV.
4. SOS Alerts: click "Enable sound & notifications" once per browser; mark handled with a note.
5. Reports & Blocks, Fare Matrix, Settings.

## Pilot (2 weeks)

- Register **10–20 real drivers** (mix of habal-habal and pedicab; at least 3 on Android 6–8 phones).
  LGU staff approve them using their real licenses.
- **10+ residents** book real rides, including Poblacion → upland barangays.
- Every tester fills one row of [`coverage-log.csv`](coverage-log.csv) per barangay visited.
- During the pilot, each morning: check Admin → Driver History for red gaps, `php artisan queue:failed`,
  and SOS/Reports.

## Feedback form (short)

**Drivers:** registration was easy? (1–5) · which photo was hardest? · offers arrived in time? · battery use OK? ·
any barangay where you lost signal? · what would you change?

**Passengers:** booking took how long? · did you see the driver coming? · was the fare as expected? ·
would you use MabiGo again? (1–5) · what would you change?

**LGU staff:** approving a driver took how long? · Live Map useful? · anything confusing in the panel?

## After the pilot

Give the coverage log and feedback to the AI agent (Prompt 11, step 8) to tune tracking intervals, search
radius and timeouts (Admin → Settings), fix bugs, and simplify confusing screens. For barangays with weak data,
make "Call driver" and the pickup details more prominent in the apps.

Commit `fix: field pilot findings and official LGU data` → tag `v0.11-pilot` **only after** the pilot ran and the
official data is loaded.
