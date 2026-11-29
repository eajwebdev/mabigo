package ph.mabinay.mabigo.driver

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import ph.mabinay.mabigo.core.model.DriverStatus
import ph.mabinay.mabigo.core.model.GeoPoint
import ph.mabinay.mabigo.core.model.LocationFix
import ph.mabinay.mabigo.core.model.RideStatus
import ph.mabinay.mabigo.core.model.VehicleType
import ph.mabinay.mabigo.core.network.ApiResult
import ph.mabinay.mabigo.core.network.error.ApiError
import ph.mabinay.mabigo.core.realtime.ExponentialBackoff
import ph.mabinay.mabigo.driver.data.LicenseDto
import ph.mabinay.mabigo.driver.data.LocationBatchResponse
import ph.mabinay.mabigo.driver.data.ProfileDto
import ph.mabinay.mabigo.driver.data.TrackingDto
import ph.mabinay.mabigo.driver.data.VehicleDto
import ph.mabinay.mabigo.driver.domain.ApprovalGate
import ph.mabinay.mabigo.driver.domain.GateDestination
import ph.mabinay.mabigo.driver.domain.LicenseBanner
import ph.mabinay.mabigo.driver.domain.OfferCountdown
import ph.mabinay.mabigo.driver.domain.PhotoSizing
import ph.mabinay.mabigo.driver.domain.TripRules
import ph.mabinay.mabigo.driver.domain.WizardStep
import ph.mabinay.mabigo.driver.domain.WizardValidation
import ph.mabinay.mabigo.driver.domain.licenseBanner
import ph.mabinay.mabigo.driver.tracking.LocationBatchApi
import ph.mabinay.mabigo.driver.tracking.LocationSender
import ph.mabinay.mabigo.driver.tracking.StopReason
import ph.mabinay.mabigo.driver.tracking.TrackingSpec
import ph.mabinay.mabigo.driver.tracking.sendIntervalMs
import java.time.LocalDate
import java.time.OffsetDateTime

class ApprovalGateTest {
    @Test
    fun `home only for approved drivers with a valid license`() {
        assertEquals(GateDestination.Login, ApprovalGate.destination(false, driver()))
        assertEquals(GateDestination.Registration, ApprovalGate.destination(true, driver(DriverStatus.Draft)))
        assertEquals(GateDestination.Waiting, ApprovalGate.destination(true, driver(DriverStatus.Pending)))
        assertEquals(GateDestination.Waiting, ApprovalGate.destination(true, driver(DriverStatus.Rejected)))
        assertEquals(GateDestination.Waiting, ApprovalGate.destination(true, driver(DriverStatus.Resubmit)))
        assertEquals(GateDestination.Suspended, ApprovalGate.destination(true, driver(DriverStatus.Suspended)))
        assertEquals(GateDestination.Suspended, ApprovalGate.destination(true, driver(DriverStatus.Approved, canGoOnline = false, expired = true)))
        assertEquals(GateDestination.Home, ApprovalGate.destination(true, driver(DriverStatus.Approved)))
    }

    @Test
    fun `license banner at 30 and 7 days`() {
        assertEquals(LicenseBanner.None, licenseBanner(31))
        assertEquals(LicenseBanner.Warning30, licenseBanner(30))
        assertEquals(LicenseBanner.Urgent7, licenseBanner(7))
        assertEquals(LicenseBanner.Expired, licenseBanner(0))
        assertEquals(LicenseBanner.None, licenseBanner(null))
    }
}

class OfferAndTripRulesTest {
    private val t0 = OffsetDateTime.parse("2026-11-28T10:00:00+08:00").toInstant().toEpochMilli()

    @Test
    fun `offer countdown uses expires_at but never more than the timeout`() {
        val o = offer(expiresAt = "2026-11-28T10:00:20+08:00")
        assertEquals(20, OfferCountdown.secondsLeft(o, t0, t0))
        assertEquals(13, OfferCountdown.secondsLeft(o, t0, t0 + 7_000))
        assertEquals(0, OfferCountdown.secondsLeft(o, t0, t0 + 25_000))
        // phone clock 10 min behind: still capped at 20 s after receiving it
        assertEquals(20, OfferCountdown.secondsLeft(o, t0 - 600_000, t0 - 600_000))
        assertEquals(20, OfferCountdown.secondsLeft(offer(expiresAt = null), t0, t0))
    }

    @Test
    fun `trip steps follow the state machine`() {
        val accepted = TripRules.actions(ride(RideStatus.Accepted), t0)
        assertTrue(accepted.canArrive && accepted.canCancel && accepted.navigateToPickup)
        assertFalse(accepted.canStart || accepted.canComplete || accepted.noShowVisible)
        val onTrip = TripRules.actions(ride(RideStatus.OnTrip), t0)
        assertTrue(onTrip.canComplete && !onTrip.canCancel && !onTrip.navigateToPickup)
    }

    @Test
    fun `no-show only 5 minutes after arrived`() {
        val r = ride(RideStatus.Arrived, arrivedAt = "2026-11-28T10:00:00+08:00", noShowAt = "2026-11-28T10:05:00+08:00")
        val early = TripRules.actions(r, t0 + 60_000)
        assertTrue(early.noShowVisible && !early.noShowEnabled)
        assertEquals(240L, early.noShowInSeconds)
        assertTrue(TripRules.actions(r, t0 + 300_000).noShowEnabled)
        // no_show_allowed_at missing: arrived_at + 5 min
        val fallback = ride(RideStatus.Arrived, arrivedAt = "2026-11-28T10:00:00+08:00")
        assertFalse(TripRules.actions(fallback, t0 + 299_000).noShowEnabled)
        assertTrue(TripRules.actions(fallback, t0 + 300_000).noShowEnabled)
    }
}

class WizardRulesTest {
    private val today = LocalDate.parse("2026-11-28")

    @Test
    fun `18+ and future license`() {
        assertTrue(WizardValidation.isAdult("2008-11-28", today))
        assertFalse(WizardValidation.isAdult("2008-11-29", today))
        assertFalse(WizardValidation.isAdult("not a date", today))
        assertTrue(WizardValidation.isFutureDate("2026-11-29", today))
        assertFalse(WizardValidation.isFutureDate("2026-11-28", today))
    }

    @Test
    fun `wizard resumes at the first incomplete step`() {
        val empty = driver(DriverStatus.Draft).copy(license = LicenseDto())
        assertEquals(WizardStep.Personal, WizardValidation.resumeStep(empty))
        val personal = empty.copy(profile = ProfileDto("Pedro Santos", "1990-01-01", 1, "Poblacion", "Purok 1", "Maria", "+639171234567"))
        assertEquals(WizardStep.Vehicle, WizardValidation.resumeStep(personal))
        val vehicle = personal.copy(vehicle = VehicleDto(VehicleType.HabalHabal, plateNo = "ABC 123"))
        assertEquals(WizardStep.License, WizardValidation.resumeStep(vehicle))
        val license = vehicle.copy(license = LicenseDto("N01", "2028-01-01"), missingDocuments = listOf("license_back"))
        assertEquals(WizardStep.Photos, WizardValidation.resumeStep(license))
        assertEquals(WizardStep.Consent, WizardValidation.resumeStep(license.copy(missingDocuments = emptyList())))
        val all = license.copy(missingDocuments = emptyList(), profile = personal.profile.copy(consentTracking = true, consentPrivacy = true))
        assertEquals(WizardStep.Review, WizardValidation.resumeStep(all))
    }

    @Test
    fun `PROFILE_INCOMPLETE keys map to steps`() {
        assertEquals(WizardStep.Photos, WizardValidation.stepForError("documents.license_back"))
        assertEquals(WizardStep.Personal, WizardValidation.stepForError("birthdate"))
        assertEquals(WizardStep.Vehicle, WizardValidation.stepForError("plate_no"))
        assertEquals(WizardStep.License, WizardValidation.stepForError("license_expires_at"))
    }

    @Test
    fun `photo compression math`() {
        assertEquals(2, PhotoSizing.sampleSize(4000, 3000))
        assertEquals(1, PhotoSizing.sampleSize(1600, 1200))
        assertEquals(1600 to 1200, PhotoSizing.target(2000, 1500))
        assertEquals(900 to 1600, PhotoSizing.target(1800, 3200))
        assertEquals(800 to 600, PhotoSizing.target(800, 600))
    }
}

class TrackingIntervalTest {
    @Test
    fun `idle and trip intervals`() {
        assertEquals(TrackingSpec(15_000, 25f), TrackingSpec.IDLE)
        assertEquals(TrackingSpec(4_000, 10f), TrackingSpec.TRIP)
        assertEquals(TrackingSpec.TRIP, TrackingSpec.from(LocationBatchResponse(onRide = true, tracking = TrackingDto(4, 10))))
        assertEquals(TrackingSpec.IDLE, TrackingSpec.from(LocationBatchResponse(onRide = false, tracking = TrackingDto(15, 25))))
        assertEquals("fallback without tracking block", TrackingSpec.TRIP, TrackingSpec.from(LocationBatchResponse(onRide = true)))
        assertEquals(5_000L, sendIntervalMs(onRide = true))
        assertEquals(15_000L, sendIntervalMs(onRide = false))
    }
}

class LocationSenderTest {
    private fun fix(t: Long) = LocationFix(GeoPoint(9.73 + t / 1e7, 122.92), 5f, 90f, 3f, t)

    private class RecordingApi(var fail: ApiError? = null) : LocationBatchApi {
        val batches = mutableListOf<List<Long>>()
        override suspend fun send(points: List<ph.mabinay.mabigo.core.database.entity.QueuedLocationEntity>, sentAt: Long): ApiResult<LocationBatchResponse> {
            fail?.let { return ApiResult.Failure(it) }
            batches += points.map { it.recordedAtMillis }
            return ApiResult.Success(LocationBatchResponse(stored = points.size))
        }
    }

    @Test
    fun `sends oldest first in batches of at most 100 and deletes only what was sent`() = runTest {
        val queue = FakeQueue()
        // inserted out of order (e.g. a late GPS callback)
        (250 downTo 1).forEach { queue.add(fix(it.toLong() * 1_000), null) }
        val api = RecordingApi()
        val sender = LocationSender(queue, api, ExponentialBackoff(jitterRatio = 0.0))
        val first = sender.sendOnce()
        assertTrue(first is LocationSender.Outcome.Sent)
        assertEquals(100, api.batches[0].size)
        assertEquals((1..100).map { it * 1_000L }, api.batches[0])
        assertEquals(150, queue.rows.size)
        sender.drain()
        assertEquals(0, queue.rows.size)
        val sentInOrder = api.batches.flatten()
        assertEquals((1..250).map { it * 1_000L }, sentInOrder)
    }

    @Test
    fun `offline - points are kept and retried with growing backoff, nothing lost`() = runTest {
        val queue = FakeQueue()
        repeat(30) { queue.add(fix(it.toLong() * 4_000), 7) } // 2 minutes of trip points
        val api = RecordingApi(fail = ApiError.Network)
        val sender = LocationSender(queue, api, ExponentialBackoff(baseMs = 2_000, maxMs = 60_000, jitterRatio = 0.0))
        val delays = (1..5).map { (sender.sendOnce() as LocationSender.Outcome.Failed).retryInMs }
        assertEquals(listOf(2_000L, 4_000L, 8_000L, 16_000L, 32_000L), delays)
        assertEquals(30, queue.rows.size)
        assertTrue(queue.rows.all { it.attempts == 5 })

        api.fail = null // back online
        sender.drain()
        assertEquals(0, queue.rows.size)
        assertEquals((0 until 30).map { it * 4_000L }, api.batches.flatten())
        assertEquals("backoff reset after success", 2_000L, run {
            api.fail = ApiError.Timeout
            queue.add(fix(999_000), null)
            (sender.sendOnce() as LocationSender.Outcome.Failed).retryInMs
        })
    }

    @Test
    fun `heartbeat stop on NOT_APPROVED, SUSPENDED, LICENSE_EXPIRED keeps the points`() = runTest {
        for ((code, reason) in listOf("NOT_APPROVED" to StopReason.NotApproved, "SUSPENDED" to StopReason.Suspended, "LICENSE_EXPIRED" to StopReason.LicenseExpired)) {
            val queue = FakeQueue().apply { add(fix(1), null) }
            val sender = LocationSender(queue, RecordingApi(fail = apiError(403, code)))
            assertEquals(LocationSender.Outcome.Stop(reason), sender.sendOnce())
            assertEquals(1, queue.rows.size)
        }
    }

    @Test
    fun `empty queue does nothing`() = runTest {
        assertEquals(LocationSender.Outcome.Empty, LocationSender(FakeQueue(), RecordingApi()).sendOnce())
    }
}
