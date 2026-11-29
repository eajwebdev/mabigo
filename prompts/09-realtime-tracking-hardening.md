# Prompt 09: Make tracking reliable (end to end)

**Before you start:** read `00-PROJECT-BRIEF.md` section 3.3. Prompts 05, 07 and 08 must be done.

## Goal
Live tracking that keeps working in weak-signal barangays, on cheap phones, and when apps are in the background.

## Tasks
1. **Connection state UI** in both apps: a small chip "Live", "Reconnecting…", or "Offline: last updated 40 s ago".
2. **Fallback ladder** (passenger + admin): Reverb WebSocket → polling every 5–10 s → FCM for status changes. Switch automatically and back.
3. **Marker smoothing**: interpolate between points; if a jump is > 500 m in < 5 s, snap without animation (GPS glitch); ignore points with accuracy > 100 m.
4. **ETA**: distance (straight line × 1.4) / speed (rolling average of the driver's last 60 s, minimum 15 km/h for habal-habal, 8 km/h for pedicab). Show as "about 4 min".
5. **Server-side checks**: speed sanity (drop points implying > 150 km/h), clock skew (use server receive time if the device clock is off by > 2 min).
6. **Reverb in production**: Supervisor config, Nginx `wss://` proxy with long timeouts, `REVERB_SCALING_ENABLED` documented for later multi-server.
7. **Load test** script (k6 or Artillery) in `mabigo-api/tests/load/`: 200 simulated drivers posting locations every 4 s + 50 passengers watching. Record CPU/RAM on the target VPS size.
8. **Admin follow mode** stays smooth with 200 drivers (throttle + cluster markers when zoomed out).
9. **Tracking audit**: admin Driver History marks gaps longer than 2 minutes while online in red, so the LGU sees when a phone was off or out of signal.

## Acceptance checklist
- [ ] Kill the WebSocket server mid-trip → passenger keeps updating via polling, then returns to live when Reverb restarts
- [ ] Load test passes on the chosen VPS with < 70% CPU
- [ ] Gaps visible in Driver History

## Commit
`feat: tracking fallbacks, smoothing, eta, load test, gap audit` → tag `v0.9-tracking`
