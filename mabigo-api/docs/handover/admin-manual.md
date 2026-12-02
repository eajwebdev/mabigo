# MabiGo Admin Manual

For LGU of Mabinay staff who approve drivers and watch over MabiGo.
Admin panel: **https://admin.example.ph** (works on a computer or a phone).

---

## 1. Signing in

1. Open the admin panel and enter your email and password.
2. After 5 wrong tries you must wait a minute.
3. Forgot your password? Ask the super admin to set a new one (Admins page).
4. Always **Sign out** (bottom of the menu) on shared computers.

## 2. Dashboard

Shows drivers waiting for approval, drivers online now, rides today and open SOS alerts. Click any box to open
that page. A yellow notice appears when approved drivers have a license expiring within 30 days.

## 3. Approving drivers (most important)

Drivers register in the **MabiGo Driver** app and upload photos. They **cannot go online** until you approve them.

1. Open **Driver Approvals**. The oldest application is at the top.
2. Click **Review**. Every photo is shown with the typed details next to it:
   - **License front/back** — check the license number, expiry date and name match what the driver typed.
   - **Selfie holding license** — the face must match the license photo; the license must be readable.
   - **Vehicle with plate** — the plate (or pedicab body number) must match.
   - **OR/CR** (habal-habal) — the plate and owner details must be readable.
   - **LGU permit** — only when the LGU requires it (Settings).
3. Click a photo to zoom; use **+ / − / Rotate**.
4. For each photo click **Accept**, or type/pick a reason (e.g. *Blurry*, *Expired*, *Name does not match*) and click **Reject**.
5. Then choose one:
   - **Approve driver** — only possible when every required photo is accepted, the license is not expired and the
     driver is 18 or older. The driver gets an SMS and a notification.
   - **Ask to resubmit** — when you rejected one or more photos. The driver is told exactly which photos to retake.
   - **Reject application** — a reason is required (e.g. fake documents).

Every decision is recorded with your name and the time.

## 4. Drivers

Search by name, plate, license number, phone or barangay. Licenses expiring within 30 days are highlighted.
Open a driver to see documents, status history, rides, ratings and reports.

- **Suspend** (reason required): the driver goes offline at once and cannot go online.
- **Reinstate**: only if the license is still valid.
- **Force offline**: sets a driver offline without suspending.

Licenses: drivers get reminders 30 and 7 days before expiry; on the expiry date the account is **suspended
automatically** until the driver uploads the new license and you approve it again.

## 5. Live Map

Every online driver, updated live. **Green** = waiting, **amber** = being offered a ride, **pink** = on a trip.
**H** = habal-habal, **P** = pedicab. When zoomed out with many drivers, nearby drivers are grouped into numbered
circles; click a circle to zoom in.

- Filter by vehicle, status or home barangay.
- Click a driver to see photo, plate, phone and current ride. Click **Follow** to keep the map centered on that driver.
- The chip at the top right shows **Live** (real time) or **Offline: using refresh** (updates every 5 seconds).

## 6. Driver History

Pick a driver and a date, then press **Play** or drag the slider. Trips are pink; movement while waiting is navy.
**Red dashed lines are gaps** of more than 2 minutes without location while the driver was online (phone off or no
signal). **Export CSV** downloads the points.

## 7. Rides

Filter by date, status or drop-off barangay, or search by ride code or passenger phone. A ride shows the route,
the timeline (requested → accepted → arrived → started → completed), passenger, driver, offers and rating.

## 8. SOS Alerts

When a passenger or driver presses SOS, every open admin page **rings** and shows a red banner.

1. On the SOS page, click **Enable sound & notifications** once on each computer/browser you use.
2. Open the alert: it shows who pressed SOS, their phone number, the ride and the map location.
3. Call the person, and the police/MDRRMO if needed. The LGU hotline also receives an SMS with the location.
4. Click **Mark handled** and write what was done.

## 9. Reports & Blocks

Drivers report passenger no-shows; passengers report rude/unsafe drivers or overcharging. **Resolve** or **Dismiss**
each report. To stop abuse, **Block** a phone number or device (for some days or permanently) and **Unblock** later.
Passengers with 3 no-shows in 30 days are blocked for 7 days automatically.

## 10. Fare Matrix

Each row: vehicle type, base fare, per-km fare, minimum fare, effective date, ordinance number. The newest row whose
effective date has arrived is used for estimates. Add a new row when a new ordinance takes effect; do not edit old rows.

## 11. Settings

Max passengers per vehicle, search radius, offer timeout, tracking retention, LGU hotline, and switches for
passenger SMS verification and LGU permit. **Barangays & places**: add or edit, click the map to set the pin.

## 12. Admins (super admin only)

Create accounts for LGU staff (temporary password, at least 10 characters), change roles, deactivate staff who
leave. You cannot deactivate your own account.

## 13. Privacy reminders

- Driver documents are private. Never download or share them outside official work.
- Location data is kept 30 days (waiting) and 90 days (trips) and then deleted automatically.
- The LGU is the personal information controller under RA 10173; follow the Data Protection Officer's instructions.

---
MabiGo is a project of the LGU of Mabinay, an initiative of the Municipal Mayor. Developed by **EAJ Web Development Services** · facebook.com/eajwebdev
