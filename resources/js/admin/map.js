// One small map API for the admin panel.
// Uses the Google Maps JavaScript API when GOOGLE_MAPS_JS_KEY is set
// (<meta name="google-maps-key">); otherwise Leaflet + OpenStreetMap so
// the panel still works in development.

import L from 'leaflet';
import 'leaflet/dist/leaflet.css';

export const MABINAY = { lat: 9.734, lng: 122.926 };

export const STATE_COLORS = {
    idle: '#22C55E',
    offered: '#F59E0B',
    on_trip: '#D81B60',
    offline: '#94A3B8',
};

/** SVG marker: coloured circle, H (habal-habal) or P (pedicab), heading arrow. */
export function markerSvg({ color = STATE_COLORS.idle, letter = 'H', size = 34, highlight = false } = {}) {
    const ring = highlight ? '#0A1235' : '#FFFFFF';
    return `<svg xmlns="http://www.w3.org/2000/svg" width="${size}" height="${size}" viewBox="0 0 40 40">
<path d="M20 1 L25 9 L15 9 Z" fill="${color}" stroke="${ring}" stroke-width="1.5"/>
<circle cx="20" cy="22" r="14" fill="${color}" stroke="${ring}" stroke-width="${highlight ? 4 : 3}"/>
<text x="20" y="27.5" font-family="Poppins,Arial,sans-serif" font-size="15" font-weight="700" fill="#fff" text-anchor="middle">${letter}</text>
</svg>`;
}

/** Cluster bubble: count of drivers in one grid cell, coloured by the most common state. */
export function clusterSvg(count, color = '#1B2760') {
    const size = count > 99 ? 46 : count > 9 ? 40 : 34;
    return { size, svg: `<svg xmlns="http://www.w3.org/2000/svg" width="${size}" height="${size}" viewBox="0 0 46 46"><circle cx="23" cy="23" r="21" fill="${color}" fill-opacity="0.9" stroke="#fff" stroke-width="3"/><text x="23" y="28.5" font-family="Poppins,Arial,sans-serif" font-size="15" font-weight="700" fill="#fff" text-anchor="middle">${count}</text></svg>` };
}

export function pinSvg(color = '#D81B60') {
    return `<svg xmlns="http://www.w3.org/2000/svg" width="30" height="40" viewBox="0 0 30 40"><path d="M15 39C11 33 2 26 2 15a13 13 0 1126 0c0 11-9 18-13 24z" fill="${color}" stroke="#fff" stroke-width="2"/><circle cx="15" cy="15" r="5" fill="#fff"/></svg>`;
}

let googlePromise = null;

function loadGoogle(key) {
    if (window.google?.maps) return Promise.resolve(window.google.maps);
    googlePromise ??= new Promise((resolve, reject) => {
        window.__mabiGoogleReady = () => resolve(window.google.maps);
        const s = document.createElement('script');
        s.src = `https://maps.googleapis.com/maps/api/js?key=${encodeURIComponent(key)}&v=weekly&callback=__mabiGoogleReady`;
        s.async = true;
        s.onerror = reject;
        document.head.appendChild(s);
    });
    return googlePromise;
}

const MUTED_STYLE = [
    { featureType: 'poi', stylers: [{ visibility: 'off' }] },
    { featureType: 'transit', stylers: [{ visibility: 'off' }] },
    { elementType: 'geometry', stylers: [{ saturation: -60 }, { lightness: 10 }] },
    { featureType: 'road', elementType: 'labels.icon', stylers: [{ visibility: 'off' }] },
];

export async function createMap(el, { center = MABINAY, zoom = 13 } = {}) {
    const key = document.querySelector('meta[name="google-maps-key"]')?.content;
    if (key) {
        try {
            return new GoogleAdapter(await loadGoogle(key), el, center, zoom);
        } catch (e) {
            console.warn('Google Maps failed to load, using OpenStreetMap', e);
        }
    }
    return new LeafletAdapter(el, center, zoom);
}

class GoogleAdapter {
    constructor(maps, el, center, zoom) {
        this.maps = maps;
        this.map = new maps.Map(el, { center, zoom, styles: MUTED_STYLE, mapTypeControl: false, streetViewControl: false, fullscreenControl: true, clickableIcons: false });
        this.markers = new Map();
        this.lines = [];
    }
    icon(svg, size) {
        return { url: 'data:image/svg+xml;charset=UTF-8,' + encodeURIComponent(svg), scaledSize: new this.maps.Size(size, size), anchor: new this.maps.Point(size / 2, size / 2) };
    }
    setMarker(id, { lat, lng, svg, size = 34, title = '', z = 1, anchorBottom = false }) {
        const position = { lat, lng };
        const icon = this.icon(svg, size);
        if (anchorBottom) icon.anchor = new this.maps.Point(size * 0.375, size);
        let m = this.markers.get(id);
        if (!m) {
            m = new this.maps.Marker({ position, map: this.map, icon, title, zIndex: z });
            this.markers.set(id, m);
        } else {
            m.setPosition(position);
            m.setIcon(icon);
            m.setZIndex(z);
        }
        return m;
    }
    onMarkerClick(id, cb) { this.markers.get(id)?.addListener('click', cb); }
    moveMarker(id, lat, lng) { this.markers.get(id)?.setPosition({ lat, lng }); }
    onZoom(cb) { this.map.addListener('zoom_changed', () => cb(this.map.getZoom())); }
    removeMarker(id) { this.markers.get(id)?.setMap(null); this.markers.delete(id); }
    hasMarker(id) { return this.markers.has(id); }
    markerIds() { return [...this.markers.keys()]; }
    panTo(lat, lng) { this.map.panTo({ lat, lng }); }
    centerOn(lat, lng, zoom) { this.map.setCenter({ lat, lng }); if (zoom) this.map.setZoom(zoom); }
    setZoom(z) { this.map.setZoom(z); }
    getZoom() { return this.map.getZoom(); }
    fit(points) {
        if (!points.length) return;
        const b = new this.maps.LatLngBounds();
        points.forEach((p) => b.extend(p));
        this.map.fitBounds(b, 40);
    }
    polyline(points, { color = '#1B2760', weight = 4, opacity = 0.9, dashed = false } = {}) {
        const line = new this.maps.Polyline({
            path: points, map: this.map, strokeColor: color, strokeWeight: weight, strokeOpacity: dashed ? 0 : opacity,
            icons: dashed ? [{ icon: { path: 'M 0,-1 0,1', strokeOpacity: 1, scale: 3 }, offset: '0', repeat: '12px' }] : [],
        });
        this.lines.push(line);
        return line;
    }
    clearLines() { this.lines.forEach((l) => l.setMap(null)); this.lines = []; }
    onClick(cb) { this.map.addListener('click', (e) => cb(e.latLng.lat(), e.latLng.lng())); }
    onUserMove(cb) { this.map.addListener('dragstart', cb); }
    invalidate() {}
}

class LeafletAdapter {
    constructor(el, center, zoom) {
        this.map = L.map(el, { zoomControl: true }).setView([center.lat, center.lng], zoom);
        L.tileLayer('https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png', {
            maxZoom: 19,
            attribution: '&copy; OpenStreetMap contributors',
        }).addTo(this.map);
        this.markers = new Map();
        this.lines = [];
        el.classList.add('mabi-leaflet');
    }
    icon(svg, size, anchorBottom) {
        return L.divIcon({ html: svg, className: 'mabi-marker', iconSize: [size, size], iconAnchor: anchorBottom ? [size * 0.375, size] : [size / 2, size / 2] });
    }
    setMarker(id, { lat, lng, svg, size = 34, title = '', z = 1, anchorBottom = false }) {
        let m = this.markers.get(id);
        const icon = this.icon(svg, size, anchorBottom);
        if (!m) {
            m = L.marker([lat, lng], { icon, title, zIndexOffset: z * 100 }).addTo(this.map);
            this.markers.set(id, m);
        } else {
            m.setLatLng([lat, lng]);
            m.setIcon(icon);
            m.setZIndexOffset(z * 100);
        }
        return m;
    }
    onMarkerClick(id, cb) { this.markers.get(id)?.on('click', cb); }
    moveMarker(id, lat, lng) { this.markers.get(id)?.setLatLng([lat, lng]); }
    onZoom(cb) { this.map.on('zoomend', () => cb(this.map.getZoom())); }
    removeMarker(id) { this.markers.get(id)?.remove(); this.markers.delete(id); }
    hasMarker(id) { return this.markers.has(id); }
    markerIds() { return [...this.markers.keys()]; }
    panTo(lat, lng) { this.map.panTo([lat, lng], { animate: true }); }
    centerOn(lat, lng, zoom) { this.map.setView([lat, lng], zoom ?? this.map.getZoom(), { animate: false }); }
    setZoom(z) { this.map.setZoom(z); }
    getZoom() { return this.map.getZoom(); }
    fit(points) {
        if (!points.length) return;
        this.map.fitBounds(L.latLngBounds(points.map((p) => [p.lat, p.lng])), { padding: [40, 40] });
    }
    polyline(points, { color = '#1B2760', weight = 4, opacity = 0.9, dashed = false } = {}) {
        const line = L.polyline(points.map((p) => [p.lat, p.lng]), { color, weight, opacity, dashArray: dashed ? '6 8' : null }).addTo(this.map);
        this.lines.push(line);
        return line;
    }
    clearLines() { this.lines.forEach((l) => l.remove()); this.lines = []; }
    onClick(cb) { this.map.on('click', (e) => cb(e.latlng.lat, e.latlng.lng)); }
    onUserMove(cb) { this.map.on('dragstart', cb); }
    invalidate() { setTimeout(() => this.map.invalidateSize(), 50); }
}
