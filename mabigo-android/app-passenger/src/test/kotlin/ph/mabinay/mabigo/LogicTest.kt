package ph.mabinay.mabigo

import ph.mabinay.mabigo.core.ui.R as UiR
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ph.mabinay.mabigo.core.model.GeoPoint
import ph.mabinay.mabigo.core.model.RideStatus
import ph.mabinay.mabigo.core.network.error.ApiError
import ph.mabinay.mabigo.core.network.model.DriverLocationDto
import ph.mabinay.mabigo.core.network.model.DriverLocationPayload
import ph.mabinay.mabigo.core.network.model.RideStatusChangedPayload
import ph.mabinay.mabigo.core.realtime.ride.RideUpdate
import ph.mabinay.mabigo.ui.ride.RideReducer
import ph.mabinay.mabigo.ui.ride.RideStage
import ph.mabinay.mabigo.ui.ride.RideUiState
import ph.mabinay.mabigo.util.BookingFailure
import ph.mabinay.mabigo.core.model.format.Peso
import ph.mabinay.mabigo.core.model.format.PhPhone
import ph.mabinay.mabigo.core.ui.ConnectionStatus
import ph.mabinay.mabigo.core.ui.UiText

class BookingFailureTest {
    @Test
    fun `blocked keeps the server message with the LGU contact`() {
        val f = BookingFailure.from(apiError(403, "BLOCKED", "This number is blocked. Call the LGU at 0917 000 0000."))
        assertTrue(f is BookingFailure.Blocked)
        assertEquals(UiText.Raw("This number is blocked. Call the LGU at 0917 000 0000."), (f as BookingFailure.Blocked).message)
    }

    @Test
    fun `active ride exists opens the existing ride`() {
        assertEquals(BookingFailure.ActiveRideExists, BookingFailure.from(apiError(409, "ACTIVE_RIDE_EXISTS")))
    }

    @Test
    fun `too many passengers uses the field error`() {
        val f = BookingFailure.from(apiError(422, "TOO_MANY_PASSENGERS", "A Habal-habal can take at most 2.", """{"passenger_count":["Maximum 2 for Habal-habal."]}"""))
        assertEquals(BookingFailure.TooManyPassengers(UiText.Raw("Maximum 2 for Habal-habal.")), f)
    }

    @Test
    fun `network and other errors`() {
        assertEquals(BookingFailure.NoInternet, BookingFailure.from(ApiError.Network))
        assertEquals(BookingFailure.NoInternet, BookingFailure.from(ApiError.Timeout))
        assertTrue(BookingFailure.from(apiError(422, "OUTSIDE_SERVICE_AREA")) is BookingFailure.Other)
    }
}

class RideReducerTest {
    private val now = java.time.OffsetDateTime.parse("2026-11-28T10:00:00+08:00").toInstant().toEpochMilli()
    private val base = RideUiState(rideId = 7)

    @Test
    fun `stage follows the status`() {
        assertEquals(RideStage.Loading, base.stage)
        assertEquals(RideStage.Searching, RideReducer.reduce(base, RideUpdate.Snapshot(sampleRide()), now).stage)
        assertEquals(RideStage.OnTrip, RideStage.of(RideStatus.OnTrip))
        assertTrue(RideStage.of(RideStatus.Expired).isFinished)
    }

    @Test
    fun `searching to tracking when RideStatusChanged arrives`() {
        val searching = RideReducer.reduce(base, RideUpdate.Snapshot(sampleRide()), now)
        val accepted = RideReducer.reduce(searching, RideUpdate.StatusChanged(RideStatusChangedPayload(7, status = RideStatus.Accepted, driver = sampleDriver)), now)
        assertEquals(RideStage.DriverComing, accepted.stage)
        assertEquals("Pedro Santos", accepted.driver?.name)
    }

    @Test
    fun `driver position from polling snapshot uses age_seconds`() {
        val ride = sampleRide(status = RideStatus.Accepted, driver = sampleDriver).copy(driverLocation = DriverLocationDto(9.73, 122.92, ageSeconds = 30))
        val s = RideReducer.reduce(base, RideUpdate.Snapshot(ride), now)
        assertEquals(GeoPoint(9.73, 122.92), s.driverPosition)
        assertEquals(now - 30_000, s.lastLocationAtMillis)
        assertEquals(30L, s.secondsSinceUpdate)
        assertTrue("30 s old -> 'Last updated' shows", s.isStale)
    }

    @Test
    fun `live location update clears staleness and old updates are ignored`() {
        val tracking = base.copy(status = RideStatus.Accepted, lastLocationAtMillis = now - 60_000, nowMillis = now)
        assertTrue(tracking.isStale)
        val fresh = RideReducer.reduce(tracking, RideUpdate.DriverMoved(DriverLocationPayload(lat = 9.731, lng = 122.921, bearing = 45.0)), now)
        assertEquals(GeoPoint(9.731, 122.921), fresh.driverPosition)
        assertEquals(45f, fresh.driverBearing)
        assertFalse(fresh.isStale)
        val older = RideReducer.reduce(fresh, RideUpdate.DriverMoved(DriverLocationPayload(lat = 1.0, lng = 1.0, recordedAt = "2001-01-01T00:00:00+00:00")), now)
        assertEquals(GeoPoint(9.731, 122.921), older.driverPosition)
    }

    @Test
    fun `live flag and load error`() {
        assertTrue(RideReducer.reduce(base, RideUpdate.Live(true), now).isLive)
        val failed = RideReducer.reduce(base, RideUpdate.FetchFailed(ApiError.Network), now)
        assertEquals(UiText.Res(UiR.string.error_no_internet), failed.loadError)
    }

    @Test
    fun `completed ride already rated is not asked again`() {
        val done = sampleRide(status = RideStatus.Completed).copy(canRate = false)
        assertTrue(RideReducer.reduce(base, RideUpdate.Snapshot(done), now).rated)
    }

    // ---- prompt 09: connection chip, marker smoothing input, ETA ----

    @Test
    fun `points with accuracy over 100 m are ignored`() {
        val tracking = base.copy(status = RideStatus.Accepted, driverPosition = GeoPoint(9.73, 122.92), lastLocationAtMillis = now - 10_000)
        val bad = RideReducer.reduce(tracking, RideUpdate.DriverMoved(DriverLocationPayload(lat = 9.80, lng = 122.99, accuracy = 150.0)), now)
        assertEquals(GeoPoint(9.73, 122.92), bad.driverPosition)
        assertEquals("still counts as contact for the chip", now, bad.lastContactMillis)
        val ok = RideReducer.reduce(tracking, RideUpdate.DriverMoved(DriverLocationPayload(lat = 9.731, lng = 122.92, accuracy = 12.0)), now)
        assertEquals(GeoPoint(9.731, 122.92), ok.driverPosition)
        val poll = sampleRide(status = RideStatus.Accepted, driver = sampleDriver).copy(driverLocation = DriverLocationDto(9.9, 122.9, accuracy = 300.0, ageSeconds = 1))
        assertEquals(GeoPoint(9.73, 122.92), RideReducer.reduce(tracking, RideUpdate.Snapshot(poll), now).driverPosition)
    }

    @Test
    fun `connection chip follows socket, network and last update`() {
        val polled = RideReducer.reduce(base, RideUpdate.Snapshot(sampleRide()), now)
        assertEquals(ConnectionStatus.Reconnecting, polled.connection)
        assertEquals(ConnectionStatus.Live, RideReducer.reduce(polled, RideUpdate.Live(true), now).connection)
        assertEquals(ConnectionStatus.Offline(40), polled.copy(isOnline = false, nowMillis = now + 40_000).connection)
    }

    @Test
    fun `ETA uses the server value while fresh, then the live position`() {
        // pickup is sampleRide's (9.7296, 122.9237); driver 2 km south
        val ride = sampleRide(status = RideStatus.Accepted, driver = sampleDriver).copy(etaMinutes = 9)
        val fromServer = RideReducer.reduce(base, RideUpdate.Snapshot(ride), now)
        assertEquals(9, fromServer.etaMinutes)
        val driverAt = GeoPoint(9.7296 - 2_000 / 111_195.0, 122.9237)
        val moved = RideReducer.reduce(
            fromServer,
            RideUpdate.DriverMoved(DriverLocationPayload(lat = driverAt.latitude, lng = driverAt.longitude, speed = 10.0)),
            now + 1_000,
        )
        // 2 km x 1.4 = 2.8 km at 36 km/h (10 m/s average) = 4.7 -> 5
        assertEquals(5, moved.etaMinutes)
        // standing still: never slower than 15 km/h for habal-habal -> 2.8 / 15 * 60 = 11.2 -> 12
        val stopped = RideReducer.reduce(fromServer, RideUpdate.DriverMoved(DriverLocationPayload(lat = driverAt.latitude, lng = driverAt.longitude, speed = 0.0)), now + 1_000)
        assertEquals(12, stopped.etaMinutes)
        assertEquals(null, moved.copy(status = RideStatus.Arrived).etaMinutes)
    }
}
