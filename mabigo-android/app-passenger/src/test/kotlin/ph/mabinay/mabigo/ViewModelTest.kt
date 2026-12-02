package ph.mabinay.mabigo

import androidx.lifecycle.SavedStateHandle
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import ph.mabinay.mabigo.core.model.AppConfig
import ph.mabinay.mabigo.core.model.Barangay
import ph.mabinay.mabigo.core.model.DropOff
import ph.mabinay.mabigo.core.model.GeoPoint
import ph.mabinay.mabigo.core.model.LocationFix
import ph.mabinay.mabigo.core.model.RideStatus
import ph.mabinay.mabigo.core.model.VehicleType
import ph.mabinay.mabigo.core.network.ApiResult
import ph.mabinay.mabigo.core.network.model.DriverLocationPayload
import ph.mabinay.mabigo.core.network.model.GoogleProfileDto
import ph.mabinay.mabigo.core.network.model.RideStatusChangedPayload
import ph.mabinay.mabigo.core.realtime.ride.RideUpdate
import ph.mabinay.mabigo.core.ui.GoogleSignInResult
import ph.mabinay.mabigo.data.BookingDraftStore
import ph.mabinay.mabigo.ui.home.HomeEvent
import ph.mabinay.mabigo.ui.home.HomeViewModel
import ph.mabinay.mabigo.ui.ride.RideEvent
import ph.mabinay.mabigo.ui.ride.RideStage
import ph.mabinay.mabigo.ui.ride.RideViewModel
import ph.mabinay.mabigo.core.network.SosDelivery
import ph.mabinay.mabigo.core.network.SosSender
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import ph.mabinay.mabigo.ui.welcome.WelcomeViewModel
import ph.mabinay.mabigo.core.ui.UiText

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModelTest {
    @get:Rule val main = MainDispatcherRule()

    private val here = LocationFix(GeoPoint(9.7296, 122.9237), 8f, null, null, 0)
    private val rides = FakeRides()
    private val draft = BookingDraftStore()
    private val lookups = FakeLookups(AppConfig(maxPassengers = mapOf(VehicleType.HabalHabal to 2, VehicleType.Pedicab to 3)))

    private fun vm() = HomeViewModel(FakeLocation(fix = here), lookups, rides, FakeGuests(), fakeAddresses, draft, FakeNetworkMonitor())

    private fun HomeViewModel.ready() {
        draft.update { it.copy(dropOff = DropOff.AtBarangay(Barangay(2, "Bagtic", GeoPoint(9.74, 122.93)))) }
    }

    @Test
    fun `gps fix sets the pickup and booking opens the ride`() = runTest {
        val vm = vm()
        assertEquals(here.point, vm.uiState.value.draft.pickup)
        vm.ready()
        vm.book()
        assertEquals(HomeEvent.OpenRide(7), vm.events.first())
        assertEquals(VehicleType.HabalHabal, rides.booked.single().vehicle)
    }

    @Test
    fun `passenger stepper is limited by the LGU config`() = runTest {
        val vm = vm()
        repeat(5) { vm.onPassengersChange(+1) }
        assertEquals(2, vm.uiState.value.draft.passengers)
        vm.onVehicleChange(VehicleType.Pedicab)
        repeat(5) { vm.onPassengersChange(+1) }
        assertEquals(3, vm.uiState.value.draft.passengers)
        vm.onVehicleChange(VehicleType.HabalHabal)
        assertEquals("clamped when switching back", 2, vm.uiState.value.draft.passengers)
    }

    @Test
    fun `ACTIVE_RIDE_EXISTS opens the existing ride`() = runTest {
        rides.bookResult = ApiResult.Failure(apiError(409, "ACTIVE_RIDE_EXISTS"))
        rides.activeResult = ApiResult.Success(sampleRide(id = 42, status = RideStatus.Accepted))
        val vm = vm().also { it.ready() }
        vm.book()
        assertEquals(HomeEvent.OpenRide(42), vm.events.first())
    }

    @Test
    fun `TOO_MANY_PASSENGERS shows under the stepper`() = runTest {
        rides.bookResult = ApiResult.Failure(apiError(422, "TOO_MANY_PASSENGERS", errors = """{"passenger_count":["Maximum 2 for Habal-habal."]}"""))
        val vm = vm().also { it.ready() }
        vm.book()
        assertEquals(UiText.Raw("Maximum 2 for Habal-habal."), vm.uiState.value.passengerError)
    }

    @Test
    fun `BLOCKED shows the LGU message and disables booking`() = runTest {
        rides.bookResult = ApiResult.Failure(apiError(403, "BLOCKED", "Blocked. Contact the LGU at 0917 000 0000."))
        val vm = vm().also { it.ready() }
        vm.book()
        assertEquals(UiText.Raw("Blocked. Contact the LGU at 0917 000 0000."), vm.uiState.value.blockedMessage)
        assertTrue(!vm.uiState.value.canBook)
    }

    @Test
    fun `missing drop-off asks for it`() = runTest {
        val vm = vm()
        vm.book()
        assertEquals(UiText.Res(R.string.home_error_no_dropoff), vm.uiState.value.message)
        assertTrue(rides.booked.isEmpty())
    }

    @Test
    fun `choose on map sets a pin drop-off`() = runTest {
        val vm = vm()
        draft.update { it.copy(pickingDropOffOnMap = true) }
        vm.onMapClick(GeoPoint(9.75, 122.94))
        val drop = vm.uiState.value.draft.dropOff
        assertTrue(drop is DropOff.Pin)
        assertEquals("Poblacion, Mabinay", drop!!.label)
    }
}

/**
 * RideViewModel runs a 1 s "last updated" ticker forever, so these tests drive the Main
 * scheduler by hand (runCurrent) instead of runTest, which would advance the ticker endlessly.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class RideViewModelTest {
    @get:Rule val main = MainDispatcherRule(StandardTestDispatcher())

    private val tracker = FakeTracker()
    private val rides = FakeRides()
    private val draft = BookingDraftStore()

    private fun vm() = RideViewModel(
        SavedStateHandle(mapOf(RideViewModel.ARG_RIDE_ID to 7L)), tracker, rides, FakeLookups(), FakeLocation(fix = null), draft, FakeNetworkMonitor(),
        SosSender(FakeNetworkMonitor(), CoroutineScope(main.dispatcher), listOf(1_000L)),
    ).also { it.clock = ph.mabinay.mabigo.ui.ride.Clock { 1_000_000L } }

    private fun emit(update: RideUpdate) {
        tracker.updates.tryEmit(update)
        main.dispatcher.scheduler.runCurrent()
    }

    @Test
    fun `searching switches to tracking on RideStatusChanged then to completed`() {
        val vm = vm()
        emit(RideUpdate.Snapshot(sampleRide()))
        assertEquals(RideStage.Searching, vm.uiState.value.stage)

        emit(RideUpdate.StatusChanged(RideStatusChangedPayload(7, status = RideStatus.Accepted, driver = sampleDriver)))
        emit(RideUpdate.DriverMoved(DriverLocationPayload(lat = 9.731, lng = 122.921)))
        assertEquals(RideStage.DriverComing, vm.uiState.value.stage)
        assertEquals(GeoPoint(9.731, 122.921), vm.uiState.value.driverPosition)

        emit(RideUpdate.StatusChanged(RideStatusChangedPayload(7, status = RideStatus.Completed)))
        assertEquals(RideStage.Completed, vm.uiState.value.stage)
    }

    @Test
    fun `polling fallback flag is shown`() {
        val vm = vm()
        emit(RideUpdate.Live(false))
        assertEquals(false, vm.uiState.value.isLive)
        emit(RideUpdate.Live(true))
        assertEquals(true, vm.uiState.value.isLive)
    }

    @Test
    fun `cancel with reason, rating and book again`() {
        val vm = vm()
        vm.cancel("I changed my plans")
        main.dispatcher.scheduler.runCurrent()
        assertEquals("I changed my plans", rides.cancelReason)
        assertEquals(RideStage.Cancelled, vm.uiState.value.stage)

        vm.onRatingChange(5)
        vm.onCommentChange("Salamat!")
        vm.submitRating()
        main.dispatcher.scheduler.runCurrent()
        assertEquals(5 to "Salamat!", rides.rated)
        assertTrue(vm.uiState.value.rated)

        draft.update { it.copy(note = "x", dropOff = DropOff.Pin(GeoPoint(9.7, 122.9), "")) }
        vm.bookAgain()
        main.dispatcher.scheduler.runCurrent()
        assertNull(draft.draft.value.dropOff)
        assertEquals(RideEvent.BookAgain, runBlocking { withTimeout(1_000) { vm.events.first() } })
    }

    @Test
    fun `SOS falls back to the pickup point when GPS has no fix`() {
        val vm = vm()
        emit(RideUpdate.Snapshot(sampleRide(status = RideStatus.OnTrip)))
        vm.sendSos() // after the 2 s hold
        main.dispatcher.scheduler.runCurrent()
        val sos = vm.uiState.value.sos
        assertTrue(sos is SosDelivery.Sent)
        assertEquals("911", (sos as SosDelivery.Sent).response.emergencyNumber)
        assertEquals(GeoPoint(9.7296, 122.9237), rides.lastSosAt)
        vm.closeSos()
        main.dispatcher.scheduler.runCurrent()
        assertEquals(SosDelivery.Idle, vm.uiState.value.sos)
    }

    @Test
    fun `driver found plays the chime once`() {
        val vm = vm()
        val events = mutableListOf<RideEvent>()
        kotlinx.coroutines.CoroutineScope(main.dispatcher).launch { vm.events.collect { events += it } }
        emit(RideUpdate.Snapshot(sampleRide()))
        emit(RideUpdate.StatusChanged(RideStatusChangedPayload(7, status = RideStatus.Accepted, driver = sampleDriver)))
        emit(RideUpdate.StatusChanged(RideStatusChangedPayload(7, status = RideStatus.Arrived, driver = sampleDriver)))
        assertEquals(listOf<RideEvent>(RideEvent.DriverFound), events)
    }
}
@OptIn(ExperimentalCoroutinesApi::class)
class WelcomeViewModelTest {
    @get:Rule val main = MainDispatcherRule()

    @Test
    fun `validates name, phone and privacy before calling the API`() = runTest {
        val guests = FakeGuests()
        val vm = WelcomeViewModel(guests, FakeNetworkMonitor())
        vm.onNameChange("J")
        vm.onPhoneChange("0917")
        vm.submit()
        val s = vm.uiState.value
        assertNotNull(s.nameError)
        assertNotNull(s.phoneError)
        assertTrue(s.privacyError)
        assertTrue(guests.sessionCalls.isEmpty())
    }

    @Test
    fun `no OTP by default`() = runTest {
        val guests = FakeGuests()
        val vm = WelcomeViewModel(guests, FakeNetworkMonitor())
        vm.onNameChange("Juan Dela Cruz")
        vm.onPhoneChange("09171234567")
        vm.onPrivacyChange(true)
        vm.submit()
        assertTrue(vm.uiState.value.done)
        assertEquals(Triple("Juan Dela Cruz", "0917 123 4567", null), guests.sessionCalls.single())
    }

    @Test
    fun `Google fills in the name and still asks for the mobile number`() = runTest {
        val guests = FakeGuests()
        val vm = WelcomeViewModel(guests, FakeNetworkMonitor())
        vm.onGoogleStarted()
        vm.onGoogleResult(GoogleSignInResult.Token("id-token"))
        assertEquals("Juan Dela Cruz", vm.uiState.value.name)
        assertEquals("juan@gmail.com", vm.uiState.value.googleEmail)
        assertTrue(guests.sessionCalls.isEmpty())

        vm.onPhoneChange("09171234567")
        vm.onPrivacyChange(true)
        vm.submit()
        assertTrue(vm.uiState.value.done)
        assertEquals("id-token", guests.lastGoogleToken)
    }

    @Test
    fun `Google restores the number of a returning passenger`() = runTest {
        val guests = FakeGuests()
        guests.googleResult = ApiResult.Success(GoogleProfileDto("Juan D.", "juan@gmail.com", "+639171234567"))
        val vm = WelcomeViewModel(guests, FakeNetworkMonitor())
        vm.onGoogleResult(GoogleSignInResult.Token("id-token"))
        assertEquals("0917 123 4567", vm.uiState.value.phone)
    }

    @Test
    fun `cancelling Google changes nothing, a failure shows a message`() = runTest {
        val vm = WelcomeViewModel(FakeGuests(), FakeNetworkMonitor())
        vm.onGoogleStarted()
        vm.onGoogleResult(GoogleSignInResult.Cancelled)
        assertEquals(null, vm.uiState.value.message)
        assertEquals(false, vm.uiState.value.googleBusy)
        vm.onGoogleResult(GoogleSignInResult.Failed)
        assertNotNull(vm.uiState.value.message)
    }

    @Test
    fun `OTP_REQUIRED asks for the SMS code and resends with it`() = runTest {
        val guests = FakeGuests(sessionResult = ApiResult.Failure(apiError(403, "OTP_REQUIRED")))
        val vm = WelcomeViewModel(guests, FakeNetworkMonitor())
        vm.onNameChange("Juan Dela Cruz")
        vm.onPhoneChange("09171234567")
        vm.onPrivacyChange(true)
        vm.submit()
        assertTrue(vm.uiState.value.otpRequired)
        assertEquals(1, guests.otpRequests)

        guests.sessionResult = null
        vm.onOtpChange("123456")
        vm.submit()
        assertEquals("123456", guests.sessionCalls.last().third)
        assertTrue(vm.uiState.value.done)
    }

    @Test
    fun `BLOCKED shows the server message`() = runTest {
        val guests = FakeGuests(sessionResult = ApiResult.Failure(apiError(403, "BLOCKED", "Blocked. Call the LGU.")))
        val vm = WelcomeViewModel(guests, FakeNetworkMonitor())
        vm.onNameChange("Juan Dela Cruz")
        vm.onPhoneChange("09171234567")
        vm.onPrivacyChange(true)
        vm.submit()
        assertEquals(UiText.Raw("Blocked. Call the LGU."), vm.uiState.value.blockedMessage)
    }
}

