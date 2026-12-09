// Small admin widgets: SOS alarm, static maps (ride route, SOS location, mini dashboard map), pin picker.

import { createMap, markerSvg, pinSvg, STATE_COLORS } from './map';
import { adminChannel, connectionState } from './realtime';

// ---------- SOS alarm (any admin page)
let audioCtx = null;
function beep() {
    try {
        audioCtx ??= new (window.AudioContext || window.webkitAudioContext)();
        const t = audioCtx.currentTime;
        [0, 0.35, 0.7].forEach((offset) => {
            const o = audioCtx.createOscillator();
            const g = audioCtx.createGain();
            o.type = 'square';
            o.frequency.value = 880;
            g.gain.setValueAtTime(0.0001, t + offset);
            g.gain.exponentialRampToValueAtTime(0.3, t + offset + 0.02);
            g.gain.exponentialRampToValueAtTime(0.0001, t + offset + 0.3);
            o.connect(g).connect(audioCtx.destination);
            o.start(t + offset);
            o.stop(t + offset + 0.32);
        });
    } catch (e) {
        console.warn('SOS sound failed', e);
    }
}

// Alerts already shown in this browser tab session, so a page change never rings twice.
const SEEN_KEY = 'mabigo.sos.seen';
const seenSos = new Set(JSON.parse(sessionStorage.getItem(SEEN_KEY) || '[]'));

function raiseSos(e) {
    // Looked up each time: Livewire navigation can swap the layout element.
    const banner = document.getElementById('sos-alarm');
    if (!banner) return;
    if (e.sos_id != null) {
        if (seenSos.has(e.sos_id)) return;
        seenSos.add(e.sos_id);
        sessionStorage.setItem(SEEN_KEY, JSON.stringify([...seenSos].slice(-100)));
    }
    beep();
    banner.querySelector('[data-text]').textContent = `SOS from ${e.raised_by === 'driver' ? 'driver' : 'passenger'} ${e.name ?? ''}${e.ride_code ? ' · ride ' + e.ride_code : ''}`;
    banner.classList.remove('hidden');
    if ('Notification' in window && Notification.permission === 'granted') {
        new Notification('MabiGo SOS', { body: banner.querySelector('[data-text]').textContent, requireInteraction: true });
    }
    window.Livewire?.dispatch('sos-raised');
}

function initSosAlarm() {
    const banner = document.getElementById('sos-alarm'); // only present in the signed-in admin layout
    if (!banner || window.__mabiSosBound) return;
    window.__mabiSosBound = true;

    adminChannel()?.listen('.SosRaised', (e) => raiseSos(e));

    // Fallback: while the socket is not connected (or there is no WebSocket server at all),
    // poll the open alerts every 10 s so an SOS still rings on every admin page.
    const endpoint = banner.dataset.pollEndpoint;
    if (!endpoint) return;
    const poll = async () => {
        if (connectionState() === 'connected') return;
        try {
            const res = await fetch(endpoint, { headers: { Accept: 'application/json' }, credentials: 'same-origin' });
            if (!res.ok) return;
            const { alerts = [] } = await res.json();
            alerts.slice().reverse().forEach((a) => raiseSos(a));
        } catch (err) {
            console.warn('SOS poll failed', err);
        }
    };
    poll();
    setInterval(poll, 10000);
}

document.addEventListener('click', (e) => {
    const btn = e.target.closest('[data-enable-alerts]');
    if (!btn) return;
    beep();
    if ('Notification' in window) Notification.requestPermission().then((p) => { btn.textContent = p === 'granted' ? 'Alerts on' : 'Notifications blocked'; });
});

// ---------- static maps: <div data-static-map data-json='{"points":[],"markers":[]}'>
async function initStaticMap(el) {
    if (el.__mabiInit) return;
    el.__mabiInit = true;
    const data = JSON.parse(el.dataset.json || '{}');
    const map = await createMap(el, { center: data.center ?? undefined, zoom: data.zoom ?? 14 });
    const all = [];
    (data.lines ?? []).forEach((l) => { if (l.points?.length > 1) { map.polyline(l.points, { color: l.color ?? STATE_COLORS.on_trip, weight: 5 }); all.push(...l.points); } });
    (data.markers ?? []).forEach((m, i) => {
        map.setMarker(`m${i}`, {
            lat: m.lat, lng: m.lng,
            svg: m.kind === 'driver' ? markerSvg({ color: STATE_COLORS[m.state] ?? STATE_COLORS.idle, letter: m.letter ?? 'H', size: 28 }) : pinSvg(m.color ?? '#D81B60'),
            size: m.kind === 'driver' ? 28 : 30, anchorBottom: m.kind !== 'driver', title: m.title ?? '',
        });
        all.push(m);
    });
    if (all.length > 1) map.fit(all); else if (all.length === 1) map.panTo(all[0].lat, all[0].lng);
    el.__mabiMap = map;
}

// ---------- pin picker: <div data-pin-picker data-lat-model="lat" data-lng-model="lng">
async function initPinPicker(el) {
    if (el.__mabiInit) return;
    el.__mabiInit = true;
    const component = window.Livewire.find(el.closest('[wire\\:id]').getAttribute('wire:id'));
    const lat = parseFloat(el.dataset.lat) || 9.734;
    const lng = parseFloat(el.dataset.lng) || 122.926;
    const map = await createMap(el, { center: { lat, lng }, zoom: 14 });
    const place = (la, ln) => map.setMarker('pin', { lat: la, lng: ln, svg: pinSvg(), size: 30, anchorBottom: true });
    if (el.dataset.lat) place(lat, lng);
    map.onClick((la, ln) => {
        place(la, ln);
        component.set(el.dataset.latModel, Number(la.toFixed(7)));
        component.set(el.dataset.lngModel, Number(ln.toFixed(7)));
    });
}

function boot() {
    initSosAlarm();
    document.querySelectorAll('[data-static-map]').forEach(initStaticMap);
    document.querySelectorAll('[data-pin-picker]').forEach(initPinPicker);
}
document.addEventListener('livewire:navigated', boot);
document.addEventListener('DOMContentLoaded', boot);
document.addEventListener('livewire:init', () => {
    window.Livewire.hook('morph.updated', () => setTimeout(boot, 0));
});
