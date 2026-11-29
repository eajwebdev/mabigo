// MabiGo load test (Prompt 09): 200 drivers posting a location every 4 s
// + 50 passengers watching their ride (polling GET /rides/{id} every 5 s, the
// app's fallback path, which is heavier than the WebSocket path).
//
// 1) php artisan mabigo:load-seed --drivers=200 --passengers=50 [--force on staging]
// 2) k6 run -e BASE_URL=https://api.example.ph/api/v1 -e DURATION=5m tests/load/tracking.js
//    (watch CPU/RAM on the server meanwhile: `vmstat 5` or `htop`)
// 3) php artisan mabigo:load-seed --cleanup
//
// Pass criteria: < 1% errors, p95 location POST < 500 ms, server CPU < 70%.

import http from 'k6/http';
import { check, sleep } from 'k6';

const BASE = __ENV.BASE_URL || 'http://127.0.0.1:8000/api/v1';
const DURATION = __ENV.DURATION || '5m';
const tokens = JSON.parse(open(__ENV.TOKENS || './tokens.json'));
const nDrivers = Number(__ENV.DRIVERS || tokens.drivers.length);
const nPassengers = Number(__ENV.PASSENGERS || tokens.passengers.length);

export const options = {
    scenarios: {
        drivers: { executor: 'constant-vus', vus: nDrivers, duration: DURATION, exec: 'driver' },
        passengers: { executor: 'constant-vus', vus: nPassengers, duration: DURATION, exec: 'passenger', startTime: '5s' },
    },
    thresholds: {
        http_req_failed: ['rate<0.01'],
        'http_req_duration{name:location}': ['p(95)<500'],
        'http_req_duration{name:ride}': ['p(95)<500'],
    },
};

const headers = (token) => ({ Authorization: `Bearer ${token}`, Accept: 'application/json', 'Content-Type': 'application/json' });

export function driver() {
    const me = tokens.drivers[(__VU - 1) % tokens.drivers.length];
    let lat = me.lat;
    let lng = me.lng;
    sleep(Math.random() * 4); // spread the first posts

    for (;;) {
        lat += (Math.random() - 0.5) * 0.0004;
        lng += (Math.random() - 0.5) * 0.0004;
        const body = JSON.stringify({
            sent_at: new Date().toISOString(),
            points: [{ lat, lng, accuracy: 8, speed: 6, bearing: Math.floor(Math.random() * 360), recorded_at: Date.now() }],
        });
        const res = http.post(`${BASE}/driver/location`, body, { headers: headers(me.token), tags: { name: 'location' } });
        check(res, { 'location 200': (r) => r.status === 200 });
        sleep(4);
    }
}

export function passenger() {
    const me = tokens.passengers[(__VU - 1) % tokens.passengers.length];
    for (;;) {
        const res = http.get(`${BASE}/rides/${me.ride_id}`, { headers: headers(me.token), tags: { name: 'ride' } });
        check(res, { 'ride 200': (r) => r.status === 200 });
        sleep(5);
    }
}
