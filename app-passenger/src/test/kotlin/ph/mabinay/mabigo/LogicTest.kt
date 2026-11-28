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
}
