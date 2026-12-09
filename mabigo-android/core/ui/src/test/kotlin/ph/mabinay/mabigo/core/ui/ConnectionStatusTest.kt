package ph.mabinay.mabigo.core.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class ConnectionStatusTest {
    @Test
    fun `live when the socket is connected and the phone is online`() {
        assertEquals(ConnectionStatus.Live, ConnectionStatus.of(isLive = true, isOnline = true, lastUpdateAgeSeconds = 2))
        // even if the last update is old (driver standing still), the socket is fine
        assertEquals(ConnectionStatus.Live, ConnectionStatus.of(isLive = true, isOnline = true, lastUpdateAgeSeconds = 300))
    }

    @Test
    fun `reconnecting while the socket is down but polling still works`() {
        assertEquals(ConnectionStatus.Reconnecting, ConnectionStatus.of(false, true, 4))
        assertEquals(ConnectionStatus.Reconnecting, ConnectionStatus.of(false, true, null))
        assertEquals(ConnectionStatus.Reconnecting, ConnectionStatus.of(false, true, 29))
    }

    @Test
    fun `polling-only servers show live while polls succeed`() {
        assertEquals(ConnectionStatus.Live, ConnectionStatus.of(false, true, 4, pollingOnly = true))
        assertEquals(ConnectionStatus.Reconnecting, ConnectionStatus.of(false, true, null, pollingOnly = true))
        assertEquals(ConnectionStatus.Offline(30), ConnectionStatus.of(false, true, 30, pollingOnly = true))
        assertEquals(ConnectionStatus.Offline(4), ConnectionStatus.of(false, false, 4, pollingOnly = true))
    }

    @Test
    fun `offline without internet or when nothing arrived for 30 s`() {
        assertEquals(ConnectionStatus.Offline(40), ConnectionStatus.of(false, false, 40))
        assertEquals(ConnectionStatus.Offline(5), ConnectionStatus.of(true, false, 5))
        assertEquals(ConnectionStatus.Offline(null), ConnectionStatus.of(false, false, null))
        assertEquals(ConnectionStatus.Offline(30), ConnectionStatus.of(false, true, 30))
    }
}
