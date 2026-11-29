// Share-trip page (/t/{token}): read-only live view for the passenger's family.
// Polls a token-protected JSON endpoint; no public WebSocket channel carries a location.

import { createMap, markerSvg, pinSvg, STATE_COLORS } from './admin/map';

async function init() {
    const root = document.querySelector('[data-share]');
    if (!root) return;

    const map = await createMap(root.querySelector('[data-map]'), { zoom: 15 });
    const statusEl = document.querySelector('[data-status]');
    const updatedEl = document.querySelector('[data-updated]');
    const etaEl = document.querySelector('[data-eta]');
    let fitted = false;
    let timer = null;

    async function refresh() {
        let data;
        try {
            const res = await fetch(root.dataset.endpoint, { headers: { Accept: 'application/json' } });
            if (!res.ok) throw new Error(res.status);
            data = await res.json();
        } catch {
            updatedEl.textContent = 'Connection problem, retrying…';
            return;
        }

        statusEl.textContent = data.status_label;
        etaEl.textContent = data.eta_minutes != null ? `about ${data.eta_minutes} min` : '';

        map.setMarker('pickup', { ...data.pickup, svg: pinSvg('#22C55E'), size: 30, anchorBottom: true, title: 'Pickup' });
        map.setMarker('dropoff', { ...data.dropoff, svg: pinSvg('#D81B60'), size: 30, anchorBottom: true, title: 'Drop-off' });

        if (data.driver_location) {
            map.setMarker('driver', {
                ...data.driver_location,
                svg: markerSvg({ color: STATE_COLORS.on_trip, letter: data.vehicle_type === 'pedicab' ? 'P' : 'H', highlight: true }),
                z: 10,
            });
            const age = data.driver_location.age_seconds;
            updatedEl.textContent = age != null && age > 30 ? `Last updated ${age} s ago` : 'Live';
        }

        if (!fitted) {
            map.fit([data.pickup, data.dropoff, data.driver_location].filter(Boolean));
            fitted = true;
        }

        if (data.ended) {
            clearInterval(timer);
            map.removeMarker('driver');
            updatedEl.textContent = 'This trip has ended. Location sharing is off.';
            root.classList.add('opacity-60');
        }
    }

    await refresh();
    timer = setInterval(refresh, 5000);
}

document.addEventListener('DOMContentLoaded', init);
