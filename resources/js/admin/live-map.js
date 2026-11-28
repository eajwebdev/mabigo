// Admin Live Map: every online driver, live over Reverb (`private-admin`),
// with a full refresh as fallback (15 s while live, 5 s while the socket is down),
// filters, a side panel, Follow mode, and clustering when zoomed out (Prompt 09).

import { clusterSvg, createMap, markerSvg, STATE_COLORS } from './map';
import { adminChannel, connectionState, onConnectionChange } from './realtime';

const STATE_Z = { on_trip: 3, offered: 2, idle: 1 };
const CLUSTER_BELOW_ZOOM = 14;   // cluster only when zoomed out…
const CLUSTER_MIN_DRIVERS = 40;  // …and there are many drivers
const SNAP_METERS = 500;         // GPS glitch: jump > 500 m in < 5 s -> snap, no animation
const SNAP_SECONDS = 5;
const MAX_ACCURACY_M = 100;

function meters(a, b) {
    const R = 6371000, r = (d) => (d * Math.PI) / 180;
    const h = Math.sin(r(b.lat - a.lat) / 2) ** 2 + Math.cos(r(a.lat)) * Math.cos(r(b.lat)) * Math.sin(r(b.lng - a.lng) / 2) ** 2;
    return 2 * R * Math.asin(Math.sqrt(h));
}

export async function initLiveMap(root) {
    if (root.__mabiInit) return;
    root.__mabiInit = true;

    const map = await createMap(root.querySelector('[data-map]'), { zoom: 13 });
    const drivers = new Map(); // id -> payload (target position)
    const shown = new Map();   // id -> {lat,lng} currently drawn
    const anim = new Map();    // id -> {from, to, start}
    const iconKey = new Map(); // id -> state|letter|selected (avoid rebuilding icons)
    let followId = null;
    let selectedId = null;
    let clustered = false;
    const filters = { vehicle: '', state: '', barangay: '' };
    const countEl = root.querySelector('[data-count]');
    const panel = root.querySelector('[data-panel]');

    const visible = (d) =>
        d.is_online !== false &&
        d.lat != null && !(d.lat === 0 && d.lng === 0) &&
        (!filters.vehicle || d.vehicle_type === filters.vehicle) &&
        (!filters.state || d.state === filters.state) &&
        (!filters.barangay || String(d.barangay_id) === filters.barangay);

    // ---------- drawing
    function drawDriver(d, pos) {
        const id = `d${d.driver_id}`;
        const key = `${d.state}|${d.vehicle_type}|${d.driver_id === selectedId}`;
        if (!map.hasMarker(id) || iconKey.get(id) !== key) {
            const isNew = !map.hasMarker(id);
            map.setMarker(id, {
                lat: pos.lat,
                lng: pos.lng,
                svg: markerSvg({ color: STATE_COLORS[d.state] ?? STATE_COLORS.idle, letter: d.vehicle_type === 'pedicab' ? 'P' : 'H', highlight: d.driver_id === selectedId }),
                title: `${d.name} · ${d.plate ?? ''}`,
                z: (STATE_Z[d.state] ?? 1) + (d.driver_id === selectedId ? 10 : 0),
            });
            iconKey.set(id, key);
            if (isNew) map.onMarkerClick(id, () => select(d.driver_id));
        } else {
            map.moveMarker(id, pos.lat, pos.lng);
        }
        shown.set(d.driver_id, pos);
    }

    function hideDriver(id) {
        map.removeMarker(`d${id}`);
        iconKey.delete(`d${id}`);
        shown.delete(id);
    }

    function clearClusters() {
        map.markerIds().filter((id) => String(id).startsWith('c')).forEach((id) => map.removeMarker(id));
    }

    // Grid clustering: one bubble per cell; the selected/followed driver always stays visible.
    function render() {
        const list = [...drivers.values()].filter(visible);
        clustered = map.getZoom() < CLUSTER_BELOW_ZOOM && list.length >= CLUSTER_MIN_DRIVERS;
        clearClusters();

        if (!clustered) {
            list.forEach((d) => drawDriver(d, shown.get(d.driver_id) ?? d));
        } else {
            const cell = 360 / 2 ** map.getZoom() / 4; // ~64 px cells
            const cells = new Map();
            for (const d of list) {
                if (d.driver_id === selectedId || d.driver_id === followId) continue;
                hideDriver(d.driver_id);
                const key = `${Math.floor(d.lat / cell)}:${Math.floor(d.lng / cell)}`;
                const c = cells.get(key) ?? { n: 0, lat: 0, lng: 0, states: {} };
                c.n++; c.lat += d.lat; c.lng += d.lng; c.states[d.state] = (c.states[d.state] ?? 0) + 1;
                cells.set(key, c);
            }
            let i = 0;
            for (const c of cells.values()) {
                const lat = c.lat / c.n, lng = c.lng / c.n;
                const top = Object.entries(c.states).sort((a, b) => b[1] - a[1])[0][0];
                const { svg, size } = clusterSvg(c.n, STATE_COLORS[top] ?? '#1B2760');
                const id = `c${i++}`;
                map.setMarker(id, { lat, lng, svg, size, title: `${c.n} drivers`, z: 0 });
                map.onMarkerClick(id, () => { map.centerOn(lat, lng, Math.min(18, map.getZoom() + 2)); });
            }
            [selectedId, followId].filter(Boolean).forEach((id) => { const d = drivers.get(id); if (d && visible(d)) drawDriver(d, shown.get(id) ?? d); });
        }
        [...drivers.values()].filter((d) => !visible(d)).forEach((d) => hideDriver(d.driver_id));
        updateCount(list);
    }

    function updateCount(list = [...drivers.values()].filter(visible)) {
        const by = (s) => list.filter((d) => d.state === s).length;
        countEl.textContent = `${list.length} online · ${by('idle')} idle · ${by('offered')} offered · ${by('on_trip')} on trip`;
    }

    // ---------- smoothing (~1 s), with snap on GPS glitches
    function moveSmoothly(d, prev) {
        const from = shown.get(d.driver_id);
        const glitch = prev && from && meters(from, d) > SNAP_METERS
            && Math.abs(new Date(d.recorded_at ?? d.location_at) - new Date(prev.recorded_at ?? prev.location_at)) / 1000 < SNAP_SECONDS;

        if (!from || glitch || clustered) {
            anim.delete(d.driver_id);
            if (!clustered || d.driver_id === selectedId || d.driver_id === followId) drawDriver(d, d);
            return;
        }
        anim.set(d.driver_id, { from, to: { lat: d.lat, lng: d.lng }, start: performance.now() });
    }

    function frame(now) {
        for (const [id, a] of anim) {
            const d = drivers.get(id);
            if (!d || !visible(d)) { anim.delete(id); continue; }
            const t = Math.min(1, (now - a.start) / 1000);
            drawDriver(d, { lat: a.from.lat + (a.to.lat - a.from.lat) * t, lng: a.from.lng + (a.to.lng - a.from.lng) * t });
            if (followId === id) map.centerOn(shown.get(id).lat, shown.get(id).lng);
            if (t >= 1) anim.delete(id);
        }
        if (root.isConnected) requestAnimationFrame(frame);
    }
    requestAnimationFrame(frame);

    function upsert(payload) {
        if (payload.accuracy != null && payload.accuracy > MAX_ACCURACY_M) return; // ignore inaccurate fixes
        const prev = drivers.get(payload.driver_id);
        const d = { ...prev, ...payload, is_online: payload.is_online ?? true };
        drivers.set(d.driver_id, d);
        const stateChanged = prev && prev.state !== d.state;
        if (!visible(d)) { hideDriver(d.driver_id); updateCount(); return; }
        if (clustered && !prev) { render(); return; }
        moveSmoothly(d, prev);
        if (stateChanged && clustered) render();
        if (followId === d.driver_id && !anim.has(d.driver_id)) map.centerOn(d.lat, d.lng);
        if (selectedId === d.driver_id) renderPanelLive(d);
        updateCount();
    }

    function remove(id) {
        drivers.delete(id);
        anim.delete(id);
        hideDriver(id);
        if (followId === id) setFollow(null);
        if (clustered) render(); else updateCount();
    }

    async function refreshAll() {
        try {
            const res = await fetch(root.dataset.endpoint, { headers: { Accept: 'application/json' }, credentials: 'same-origin' });
            if (!res.ok) return;
            const { drivers: list } = await res.json();
            const seen = new Set();
            list.forEach((p) => { seen.add(p.driver_id); upsert(p); });
            [...drivers.keys()].filter((id) => !seen.has(id)).forEach(remove);
            render();
        } catch (e) {
            console.warn('live map refresh failed', e);
        }
    }

    // ---------- side panel + follow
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
        [prevSel, id].forEach((x) => { const d = x && drivers.get(x); if (d && visible(d)) drawDriver(d, shown.get(x) ?? d); });
        const d = drivers.get(id);
        panel.classList.remove('hidden');
        panel.querySelector('[data-p-name]').textContent = d?.name ?? '…';
        panel.querySelector('[data-p-body]').innerHTML = '<p class="text-sm text-slate-brand">Loading…</p>';
        if (d) renderPanelLive(d);
        try {
            const res = await fetch(root.dataset.detailEndpoint.replace('__ID__', id), { headers: { Accept: 'application/json' }, credentials: 'same-origin' });
            panel.querySelector('[data-p-body]').innerHTML = (await res.json()).html;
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
        const d = old && drivers.get(old);
        if (d && visible(d)) drawDriver(d, shown.get(old) ?? d);
        render();
    });
    map.onUserMove(() => { if (followId) setFollow(null); });
    map.onZoom(() => render());

    root.querySelectorAll('[data-filter]').forEach((sel) =>
        sel.addEventListener('change', () => { filters[sel.dataset.filter] = sel.value; render(); }),
    );

    // ---------- realtime + fallback ladder (socket -> polling)
    const channel = adminChannel();
    let wsEvents = 0;
    channel?.listen('.DriverLocationUpdated', (e) => { wsEvents++; upsert(e); });
    channel?.listen('.DriverWentOffline', (e) => remove(e.driver_id));
    channel?.listen('.DriverStatusChanged', (e) => { if (e.status !== 'approved') remove(e.driver_id); });

    await refreshAll();
    let timer = null;
    const schedule = () => {
        clearInterval(timer);
        const every = connectionState() === 'connected' ? 15000 : 5000;
        timer = setInterval(() => { if (!root.isConnected) { clearInterval(timer); return; } refreshAll(); }, every);
    };
    schedule();
    onConnectionChange((s) => { if (s === 'connected') refreshAll(); schedule(); });

    // test hook (used by the browser acceptance check)
    root.__mabi = {
        drivers, map, wsEvents: () => wsEvents,
        follow: (id) => { select(id); setFollow(id); },
        clustered: () => clustered,
        upsert,
    };
}

function boot() {
    document.querySelectorAll('[data-live-map]').forEach(initLiveMap);
}
document.addEventListener('livewire:navigated', boot);
document.addEventListener('DOMContentLoaded', boot);
