// Driver History: replay one driver's day from driver_locations + ride_locations.
// Trips are pink, idle movement navy, gaps > 2 min while online are red (dashed).

import { createMap, markerSvg, pinSvg, STATE_COLORS } from './map';

export async function initHistory(root) {
    if (root.__mabiInit) return;
    root.__mabiInit = true;

    const data = JSON.parse(root.querySelector('[data-history-json]')?.textContent || '{}');
    const map = await createMap(root.querySelector('[data-map]'), { zoom: 13 });
    const points = data.points ?? [];
    const slider = root.querySelector('[data-slider]');
    const clock = root.querySelector('[data-clock]');
    const playBtn = root.querySelector('[data-play]');

    if (!points.length) return;

    // Draw segments: idle vs trip, and gaps.
    let seg = [points[0]];
    for (let i = 1; i < points.length; i++) {
        const a = points[i - 1];
        const b = points[i];
        if (b.gap_before) {
            flush(seg);
            map.polyline([a, b], { color: '#EF4444', weight: 3, dashed: true });
            seg = [b];
            continue;
        }
        if (!!a.ride_id !== !!b.ride_id) {
            seg.push(b);
            flush(seg);
            seg = [b];
            continue;
        }
        seg.push(b);
    }
    flush(seg);

    function flush(s) {
        if (s.length < 2) return;
        const trip = s.some((p) => p.ride_id);
        map.polyline(s, { color: trip ? STATE_COLORS.on_trip : '#1B2760', weight: trip ? 5 : 3, opacity: trip ? 0.95 : 0.7 });
    }

    (data.trips ?? []).forEach((t) => {
        if (t.pickup) map.setMarker(`pu${t.id}`, { ...t.pickup, svg: pinSvg('#22C55E'), size: 30, anchorBottom: true, title: `${t.code} pickup` });
        if (t.dropoff) map.setMarker(`do${t.id}`, { ...t.dropoff, svg: pinSvg('#D81B60'), size: 30, anchorBottom: true, title: `${t.code} drop-off` });
    });

    map.fit(points);

    const letter = data.vehicle_type === 'pedicab' ? 'P' : 'H';
    function show(i) {
        const p = points[i];
        map.setMarker('replay', { lat: p.lat, lng: p.lng, svg: markerSvg({ color: p.ride_id ? STATE_COLORS.on_trip : STATE_COLORS.idle, letter, highlight: true }), z: 50 });
        clock.textContent = new Date(p.t).toLocaleTimeString();
        slider.value = i;
    }

    slider.max = points.length - 1;
    slider.addEventListener('input', () => show(Number(slider.value)));
    show(0);

    let timer = null;
    playBtn.addEventListener('click', () => {
        if (timer) {
            clearInterval(timer);
            timer = null;
            playBtn.textContent = 'Play';
            return;
        }
        playBtn.textContent = 'Pause';
        timer = setInterval(() => {
            const next = Number(slider.value) + 1;
            if (next >= points.length || !root.isConnected) {
                clearInterval(timer);
                timer = null;
                playBtn.textContent = 'Play';
                return;
            }
            show(next);
        }, Math.max(20, 15000 / points.length));
    });
}

function boot() {
    document.querySelectorAll('[data-history]').forEach(initHistory);
}
document.addEventListener('livewire:navigated', boot);
document.addEventListener('DOMContentLoaded', boot);
