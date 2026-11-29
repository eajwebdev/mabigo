package ph.mabinay.mabigo.core.realtime

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import ph.mabinay.mabigo.core.model.RideStatus
import ph.mabinay.mabigo.core.network.ApiResult
import ph.mabinay.mabigo.core.network.model.RideDto
import ph.mabinay.mabigo.core.network.model.RidePointDto
import ph.mabinay.mabigo.core.realtime.ride.DefaultRideTracker
import ph.mabinay.mabigo.core.realtime.ride.RideFetcher
import ph.mabinay.mabigo.core.realtime.ride.RideRefreshSignals
import ph.mabinay.mabigo.core.realtime.ride.RideTrackerConfig
import ph.mabinay.mabigo.core.realtime.ride.RideUpdate

private class FakeRealtime : RealtimeClient {
    val state = MutableStateFlow<RealtimeConnectionState>(RealtimeConnectionState.Idle)
    val bus = MutableSharedFlow<RealtimeEvent>(extraBufferCapacity = 16)
    var connects = 0
    override val connectionState: StateFlow<RealtimeConnectionState> = state
    override val events: SharedFlow<RealtimeEvent> = bus
    override fun connect() { connects++ }
    override fun disconnect() {}
    override fun channel(name: String): Flow<RealtimeEvent> = bus.filter { it.channel == name }
}

@OptIn(ExperimentalCoroutinesApi::class)
class RideTrackerTest {
    private val json = Json { ignoreUnknownKeys = true }
    private val channel = RealtimeChannels.ride(7)

    private fun ride(status: RideStatus) =
        RideDto(id = 7, status = status, pickup = RidePointDto(9.73, 122.92), dropoff = RidePointDto(9.74, 122.93))

    @Test
    fun `polls every 5 s while the socket is down`() = runTest {
        val realtime = FakeRealtime()
        var fetches = 0
        val tracker = DefaultRideTracker(realtime, RideFetcher { fetches++; ApiResult.Success(ride(RideStatus.Searching)) }, json, RideTrackerConfig())
        val updates = mutableListOf<RideUpdate>()
        val job = launch { tracker.track(7).collect { updates += it } }

        runCurrent()
        assertEquals(1, realtime.connects)
        assertEquals("initial fetch", 1, fetches)
        advanceTimeBy(15_001)
        assertEquals("3 polls in 15 s while not live", 4, fetches)
        assertTrue(updates.contains(RideUpdate.Live(false)))
        job.cancel()
    }

    private fun location(lat: Double) =
        RealtimeEvent.Message(channel, "DriverLocationUpdated", """{"ride_id":7,"lat":$lat,"lng":122.92,"recorded_at":"2026-11-28T10:00:01+08:00"}""")

    @Test
    fun `stops polling while live and resumes when the socket drops`() = runTest {
        val realtime = FakeRealtime()
        var fetches = 0
        val tracker = DefaultRideTracker(realtime, RideFetcher { fetches++; ApiResult.Success(ride(RideStatus.OnTrip)) }, json, RideTrackerConfig())
        val updates = mutableListOf<RideUpdate>()
        val job = launch { tracker.track(7).collect { updates += it } }
        runCurrent()

        realtime.state.value = RealtimeConnectionState.Connected("1.2")
        realtime.bus.emit(RealtimeEvent.Subscribed(channel))
        runCurrent()
        assertTrue(updates.contains(RideUpdate.Live(true)))
        val afterSubscribe = fetches // initial + catch-up after subscription
        // driver points every 4 s over the socket: no polling, only the 30 s refresh
        repeat(6) { i ->
            advanceTimeBy(4_000)
            realtime.bus.emit(location(9.73 + i * 0.0001))
            runCurrent()
        }
        assertEquals("no polling while live and events flow", afterSubscribe, fetches)
        advanceTimeBy(6_001)
        assertEquals("30 s live refresh", afterSubscribe + 1, fetches)

        realtime.state.value = RealtimeConnectionState.Reconnecting(1, 1_000, "down")
        runCurrent()
        assertEquals(RideUpdate.Live(false), updates.filterIsInstance<RideUpdate.Live>().last())
        val beforeFallback = fetches
        advanceTimeBy(10_001)
        assertEquals("polling fallback resumes", beforeFallback + 2, fetches)

        // Socket back: Live only after the channel is subscribed again, then polling stops.
        realtime.state.value = RealtimeConnectionState.Connected("1.3")
        runCurrent()
        assertEquals(RideUpdate.Live(false), updates.filterIsInstance<RideUpdate.Live>().last())
        realtime.bus.emit(RealtimeEvent.Subscribed(channel))
        runCurrent()
        assertEquals(RideUpdate.Live(true), updates.filterIsInstance<RideUpdate.Live>().last())
        val afterResubscribe = fetches
        advanceTimeBy(4_000); realtime.bus.emit(location(9.74)); runCurrent()
        advanceTimeBy(4_000); realtime.bus.emit(location(9.75)); runCurrent()
        assertEquals("back to live: polling stopped", afterResubscribe, fetches)
        job.cancel()
    }

    @Test
    fun `refreshes when live but the channel is quiet for 10 s`() = runTest {
        // e.g. the API skips broadcasts for 30 s after a Reverb failure (circuit breaker)
        val realtime = FakeRealtime()
        var fetches = 0
        val tracker = DefaultRideTracker(realtime, RideFetcher { fetches++; ApiResult.Success(ride(RideStatus.OnTrip)) }, json, RideTrackerConfig())
        val job = launch { tracker.track(7).collect { } }
        runCurrent()
        realtime.state.value = RealtimeConnectionState.Connected("1.2")
        realtime.bus.emit(RealtimeEvent.Subscribed(channel))
        runCurrent()
        val live = fetches
        advanceTimeBy(9_000)
        assertEquals(live, fetches)
        advanceTimeBy(1_001)
        assertEquals("quiet for 10 s -> refresh", live + 1, fetches)
        advanceTimeBy(10_000)
        assertEquals(live + 2, fetches)
        job.cancel()
    }

    @Test
    fun `a push for the ride refreshes at once`() = runTest {
        val realtime = FakeRealtime()
        val signals = RideRefreshSignals()
        var fetches = 0
        val tracker = DefaultRideTracker(realtime, RideFetcher { fetches++; ApiResult.Success(ride(RideStatus.Accepted)) }, json, RideTrackerConfig(), signals)
        val job = launch { tracker.track(7).collect { } }
        runCurrent()
        assertEquals(1, fetches)
        signals.ping(8) // another ride
        runCurrent()
        assertEquals(1, fetches)
        signals.ping(7)
        runCurrent()
        assertEquals(2, fetches)
        job.cancel()
    }
    @Test
    fun `socket events are decoded`() = runTest {
        val realtime = FakeRealtime()
        val tracker = DefaultRideTracker(realtime, RideFetcher { ApiResult.Success(ride(RideStatus.Searching)) }, json, RideTrackerConfig())
        val updates = mutableListOf<RideUpdate>()
        val job = launch { tracker.track(7).collect { updates += it } }
        runCurrent()

        realtime.bus.emit(
            RealtimeEvent.Message(
                channel, "RideStatusChanged",
                """{"ride_id":7,"code":"MG-1","status":"accepted","status_label":"Accepted","driver":{"id":3,"name":"Pedro","plate":"ABC","rating_avg":"4.75","lgu_verified":true},"at":"2026-11-28T10:00:00+08:00"}""",
            ),
        )
        realtime.bus.emit(
            RealtimeEvent.Message(channel, "DriverLocationUpdated", """{"ride_id":7,"driver_id":3,"lat":9.731,"lng":122.921,"bearing":90,"recorded_at":"2026-11-28T10:00:01+08:00"}"""),
        )
        runCurrent()

        val status = updates.filterIsInstance<RideUpdate.StatusChanged>().single().payload
        assertEquals(RideStatus.Accepted, status.status)
        assertEquals(4.75, status.driver?.ratingAvg)
        assertEquals(true, status.driver?.lguVerified)
        val moved = updates.filterIsInstance<RideUpdate.DriverMoved>().single().location
        assertEquals(9.731, moved.lat, 1e-9)
        assertEquals(90.0, moved.bearing)
        job.cancel()
    }
}
