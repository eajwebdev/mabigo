// Real-time connection status chip + helpers for the private `admin` channel.

const listeners = new Set();
let state = 'connecting';

export function connectionState() {
    return state;
}

export function onConnectionChange(cb) {
    listeners.add(cb);
    cb(state);
    return () => listeners.delete(cb);
}

function paint() {
    const chip = document.getElementById('realtime-status');
    if (!chip) return;
    const dot = chip.querySelector('[data-dot]');
    const label = chip.querySelector('[data-label]');
    const map = {
        connected: ['bg-success', 'Live'],
        connecting: ['bg-amber-400', 'Connecting…'],
        unavailable: ['bg-red-500', 'Offline: using refresh'],
        failed: ['bg-red-500', 'Offline: using refresh'],
        disconnected: ['bg-red-500', 'Reconnecting…'],
        polling: ['bg-success', 'Live (auto-refresh)'],
    };
    const [color, text] = map[state] ?? map.connecting;
    dot.className = `size-2 rounded-full ${color}`;
    label.textContent = text;
}

export function initRealtimeStatus() {
    const pusher = window.Echo?.connector?.pusher;
    if (!window.Echo) state = 'polling'; // no WebSocket server configured: pages poll instead
    if (!pusher || pusher.__mabiBound) {
        paint();
        return;
    }
    pusher.__mabiBound = true;
    pusher.connection.bind('state_change', ({ current }) => {
        state = current;
        paint();
        listeners.forEach((cb) => cb(state));
    });
    state = pusher.connection.state;
    paint();
}

export function adminChannel() {
    return window.Echo?.private('admin');
}

document.addEventListener('livewire:navigated', initRealtimeStatus);
document.addEventListener('DOMContentLoaded', initRealtimeStatus);
