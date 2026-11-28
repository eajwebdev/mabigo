// Admin Live Map: every online driver, live over Reverb (`private-admin`),
// with a 15 s full refresh as a fallback, filters, a side panel and Follow mode.

import { createMap, markerSvg, STATE_COLORS } from './map';
import { adminChannel, onConnectionChange } from './realtime';

const STATE_Z = { on_trip: 3, offered: 2, idle: 1 };

export async function initLiveMap(root) {
    if (root.__mabiInit) return;
    root.__mabiInit = true;

    const mapEl = root.querySelector('[data-map]');
    const map = await createMap(mapEl, { zoom: 13 });
    const drivers = new Map(); // id -> payload
    const anim = new Map(); // id -> {from, to, start}
    let followId = null;
    let selectedId = null;
    const filters = { vehicle: '', state: '', barangay: '' };
    const countEl = root.querySelector('[data-count]');
    const panel = root.querySelector('[data-panel]');

    const visible = (d) =>
        d.is_online !== false &&
        d.lat != null && !(d.lat === 0 && d.lng === 0) &&
        (!filters.vehicle || d.vehicle_type === filters.vehicle) &&
        (!filters.state || d.state === filters.state) &&
        (!filters.barangay || String(d.barangay_id) === filters.barangay);

    function draw(d, pos = d) {
        const id = `d${d.driver_id}`;
        if (!visible(d)) {
            map.removeMarker(id);
            return;
        }
        const isNew = !map.hasMarker(id);
        map.setMarker(id, {
            lat: pos.lat,
            lng: pos.lng,
            svg: markerSvg({ color: STATE_COLORS[d.state] ?? STATE_COLORS.idle, letter: d.vehicle_type === 'pedicab' ? 'P' : 'H', highlight: d.driver_id === selectedId }),
            title: `${d.name} · ${d.plate ?? ''}`,
            z: (STATE_Z[d.state] ?? 1) + (d.driver_id === selectedId ? 10 : 0),
        });
        if (isNew) map.onMarkerClick(id, () => select(d.driver_id));
    }

    function updateCount() {
        const list = [...drivers.values()].filter(visible);
        const by = (s) => list.filter((d) => d.state === s).length;
        countEl.textContent = `${list.length} online · ${by('idle')} idle · ${by('offered')} offered · ${by('on_trip')} on trip`;
    }

    // Smoothly move a marker to its new position over ~1 s.
    function animateTo(d, prev) {
        if (!prev || prev.lat == null) {
            draw(d);
            return;
        }
        anim.set(d.driver_id, { from: { lat: prev.lat, lng: prev.lng }, to: { lat: d.lat, lng: d.lng }, start: performance.now() });
    }

    function frame(now) {
        for (const [id, a] of anim) {
            const t = Math.min(1, (now - a.start) / 1000);
            const d = drivers.get(id);
            if (!d) { anim.delete(id); continue; }
            draw(d, { lat: a.from.lat + (a.to.lat - a.from.lat) * t, lng: a.from.lng + (a.to.lng - a.from.lng) * t });
            if (t >= 1) anim.delete(id);
        }
        if (root.isConnected) requestAnimationFrame(frame);
    }
    requestAnimationFrame(frame);

    function upsert(payload) {
        const prev = drivers.get(payload.driver_id);
        const d = { ...prev, ...payload, is_online: payload.is_online ?? true };
        drivers.set(d.driver_id, d);
        animateTo(d, prev);
        if (followId === d.driver_id && d.lat != null) map.panTo(d.lat, d.lng);
        if (selectedId === d.driver_id) renderPanelLive(d);
        updateCount();
    }

    function remove(id) {
        drivers.delete(id);
        map.removeMarker(`d${id}`);
        if (followId === id) setFollow(null);
        updateCount();
    }

    async function refreshAll() {
        try {
            const res = await fetch(root.dataset.endpoint, { headers: { Accept: 'application/json' }, credentials: 'same-origin' });
            if (!res.ok) return;
            const { drivers: list } = await res.json();
            const seen = new Set();
            list.forEach((p) => { seen.add(p.driver_id); upsert(p); });
            [...drivers.keys()].filter((id) => !seen.has(id)).forEach(remove);
        } catch (e) {
            console.warn('live map refresh failed', e);
        }
    }

    // ---- side panel
    function setFollow(id) {
        followId = id;
        root.querySelectorAll('[data-follow]').forEach((b) => {
            b.textContent = followId ? 'Following… (tap to stop)' : 'Follow';
            b.classList.toggle('bg-pink', !!followId);
            b.classList.toggle('text-white', !!followId);
        });
        root.dataset.following = followId ?? '';
        const d = followId && drivers.get(followId);
        if (d) map.centerOn(d.lat, d.lng, Math.max(16, map.getZoom()));
    }

    function renderPanelLive(d) {
        panel.querySelector('[data-p-state]').textContent = ({ idle: 'Idle', offered: 'Offered a ride', on_trip: 'On trip' })[d.state] ?? d.state;
        panel.querySelector('[data-p-state]').style.background = STATE_COLORS[d.state] ?? STATE_COLORS.idle;
        panel.querySelector('[data-p-updated]').textContent = d.location_at ? new Date(d.location_at).toLocaleTimeString() : '—';
    }

    async function select(id) {
        const prevSel = selectedId;
        selectedId = id;
        if (prevSel && drivers.get(prevSel)) draw(drivers.get(prevSel));
        const d = drivers.get(id);
        if (d) draw(d);
        panel.classList.remove('hidden');
        panel.querySelector('[data-p-name]').textContent = d?.name ?? '…';
        panel.querySelector('[data-p-body]').innerHTML = '<p class="text-sm text-slate-brand">Loading…</p>';
        if (d) renderPanelLive(d);
        try {
            const res = await fetch(root.dataset.detailEndpoint.replace('__ID__', id), { headers: { Accept: 'application/json' }, credentials: 'same-origin' });
            const info = await res.json();
            panel.querySelector('[data-p-body]').innerHTML = info.html;
        } catch {
            panel.querySelector('[data-p-body]').innerHTML = '<p class="text-sm text-red-600">Could not load driver details.</p>';
        }
    }

    root.querySelectorAll('[data-follow]').forEach((b) => b.addEventListener('click', () => setFollow(followId === selectedId ? null : selectedId)));
    root.querySelector('[data-close]')?.addEventListener('click', () => {
        panel.classList.add('hidden');
        const old = selectedId;
        selectedId = null;
        setFollow(null);
        if (old && drivers.get(old)) draw(drivers.get(old));
    });
    map.onUserMove(() => { if (followId) setFollow(null); });

    root.querySelectorAll('[data-filter]').forEach((sel) =>
        sel.addEventListener('change', () => {
            filters[sel.dataset.filter] = sel.value;
            drivers.forEach((d) => draw(d));
            updateCount();
        }),
    );

    // ---- realtime
    const channel = adminChannel();
    let wsEvents = 0;
    channel?.listen('.DriverLocationUpdated', (e) => { wsEvents++; upsert(e); });
    channel?.listen('.DriverWentOffline', (e) => remove(e.driver_id));
    channel?.listen('.DriverStatusChanged', (e) => { if (e.status !== 'approved') remove(e.driver_id); });

    await refreshAll();
    const timer = setInterval(() => { if (!root.isConnected) { clearInterval(timer); return; } refreshAll(); }, 15000);
    onConnectionChange((s) => { if (s === 'connected') refreshAll(); });

    // test hook (used by the browser acceptance check)
    root.__mabi = { drivers, follow: (id) => { select(id); setFollow(id); }, map, wsEvents: () => wsEvents };
}

function boot() {
    document.querySelectorAll('[data-live-map]').forEach(initLiveMap);
}
document.addEventListener('livewire:navigated', boot);
document.addEventListener('DOMContentLoaded', boot);
