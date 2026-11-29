package ph.mabinay.mabigo.driver

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ph.mabinay.mabigo.core.model.GeoPoint
import ph.mabinay.mabigo.core.model.RideStatus
import ph.mabinay.mabigo.core.model.SpeedSample
import ph.mabinay.mabigo.core.model.SpeedWindow
import ph.mabinay.mabigo.core.network.ApiResult
import ph.mabinay.mabigo.core.network.model.RideDto
import ph.mabinay.mabigo.core.network.model.RidePointDto
import ph.mabinay.mabigo.core.realtime.RealtimeConnectionState
import ph.mabinay.mabigo.core.ui.ConnectionStatus
import ph.mabinay.mabigo.driver.data.OfferDto
import ph.mabinay.mabigo.driver.tracking.OfferFallbackPoller
import ph.mabinay.mabigo.driver.ui.home.HomeUiState
import ph.mabinay.mabigo.driver.ui.trip.TripUiState

@OptIn(ExperimentalCoroutinesApi::class)
class TrackingFallbackTest {
    private val offer = OfferDto(rideId = 41, pickup = RidePointDto(9.73, 122.92), dropoff = RidePointDto(9.74, 122.93))

    @Test
    fun `offers are polled every 5 s while the socket is down and stop once it is back`() = runTest {
        val connection = MutableStateFlow<RealtimeConnectionState>(RealtimeConnectionState.Reconnecting(1, 1_000, "down"))
        var polls = 0
        val shown = mutableListOf<OfferDto>()
        var contacts = 0
        val poller = OfferFallbackPoller(
            connection = connection,
            fetch = { polls++; ApiResult.Success(if (polls == 2) offer else null) },
            isIdle = { true },
            onOffer = { shown += it },
            onContact = { contacts++ },
            now = { testScheduler.currentTime },
        )
        val job = launch { poller.run() }
        runCurrent()
        advanceTimeBy(10_001)
        assertEquals("t = 0, 5, 10 s", 3, polls)
        assertEquals(listOf(offer), shown)
        assertEquals(3, contacts)

        // Socket back: keep polling 35 s (API skips broadcasts 30 s after a Reverb failure), then stop.
        connection.value = RealtimeConnectionState.Connected("1.1")
        advanceTimeBy(40_000)
        val afterGrace = polls
        advanceTimeBy(30_000)
        assertEquals("no polling while live", afterGrace, polls)
        job.cancel()
    }

    @Test
    fun `no offer polling on a trip`() {
        val poller = OfferFallbackPoller(MutableStateFlow(RealtimeConnectionState.Idle), { ApiResult.Success(null) }, { false }, {}, {})
        assertFalse(poller.shouldPoll(RealtimeConnectionState.Idle, null, 0, idle = false))
        assertTrue(poller.shouldPoll(RealtimeConnectionState.Idle, null, 0, idle = true))
        assertTrue(poller.shouldPoll(RealtimeConnectionState.Connected("1"), 0, 34_000, idle = true))
        assertFalse(poller.shouldPoll(RealtimeConnectionState.Connected("1"), 0, 35_000, idle = true))
    }

    @Test
    fun `home chip`() {
        val now = 100_000L
        assertEquals(ConnectionStatus.Live, HomeUiState(socketLive = true, lastContactAtMillis = now - 50_000, nowMillis = now).connection)
        assertEquals(ConnectionStatus.Reconnecting, HomeUiState(socketLive = false, lastContactAtMillis = now - 5_000, nowMillis = now).connection)
        assertEquals(ConnectionStatus.Offline(40), HomeUiState(socketLive = false, isOnline = false, lastContactAtMillis = now - 40_000, nowMillis = now).connection)
    }

    private val pickup = GeoPoint(9.7296, 122.9237)
    private fun north(meters: Double) = GeoPoint(pickup.latitude - meters / 111_195.0, pickup.longitude)
    private fun ride(status: RideStatus, eta: Int? = null) =
        RideDto(7, "MBG-7", status, pickup = RidePointDto(pickup.latitude, pickup.longitude), dropoff = RidePointDto(9.75, 122.93), etaMinutes = eta)

    @Test
    fun `driver ETA to pickup from own GPS, server value while fresh`() {
        val me = north(2_000.0) // 2.8 km by road
        val speed = SpeedWindow() + SpeedSample(me, 0, 10.0) // 36 km/h
        val local = TripUiState(ride = ride(RideStatus.Accepted, eta = 9), me = me, now = 1_000, speed = speed, positionSinceServerEta = true)
        assertEquals(true, local.etaToPickup)
        assertEquals("2.8 km at 36 km/h = 4.7 -> 5", 5, local.etaMinutes)
        val fresh = local.copy(serverEtaMinutes = 9, serverEtaAtMillis = 0, positionSinceServerEta = false)
        assertEquals(9, fresh.etaMinutes)
        assertNull("no ETA once arrived", local.copy(ride = ride(RideStatus.Arrived)).etaMinutes)
        assertEquals(false, local.copy(ride = ride(RideStatus.OnTrip)).etaToPickup)
    }
}
