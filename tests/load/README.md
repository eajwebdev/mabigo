# Load test (Prompt 09)

Target: **200 drivers** posting a location every 4 s (trip-mode rate, the worst case) and **50 passengers**
watching their ride, on the production VPS size, with **CPU under 70 %**.

```bash
# on a STAGING copy of the server (never production data)
php artisan mabigo:load-seed --drivers=200 --passengers=50 --force
k6 run -e BASE_URL=https://api.staging.example.ph/api/v1 -e TOKENS=tests/load/tokens.json -e DURATION=10m tests/load/tracking.js
# meanwhile on the server: vmstat 5   (or htop) and note CPU %, RAM, load average
php artisan mabigo:load-seed --cleanup --force
```

The `drivers` scenario sends one point every 4 s per driver (≈ 50 requests/s for 200 drivers); the
`passengers` scenario polls `GET /rides/{id}` every 5 s (the app's fallback path; with a working WebSocket
the real load is lower). k6 fails the run if more than 1 % of requests fail or p95 latency exceeds 500 ms.

## Results log

Record each run here (fill in on the real VPS; local Windows runs are only a script check).

| Date | Server | Drivers / passengers | Duration | Requests/s | p95 location | Errors | CPU peak | RAM | Pass? |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| | 2 vCPU / 4 GB (target) | 200 / 50 | 10 min | | | | | | |
