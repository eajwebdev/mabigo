package ph.mabinay.mabigo.driver

import androidx.lifecycle.SavedStateHandle
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import ph.mabinay.mabigo.core.database.repository.LookupRepository
import ph.mabinay.mabigo.core.datastore.SettingsStore
import ph.mabinay.mabigo.core.location.LocationPermissionStatus
import ph.mabinay.mabigo.core.model.AppConfig
import ph.mabinay.mabigo.core.model.Barangay
import ph.mabinay.mabigo.core.model.DriverStatus
import ph.mabinay.mabigo.core.model.DropOff
import ph.mabinay.mabigo.core.model.GeoPoint
import ph.mabinay.mabigo.core.network.ApiResult
import ph.mabinay.mabigo.core.ui.GoogleSignInResult
import ph.mabinay.mabigo.core.ui.UiText
import ph.mabinay.mabigo.driver.data.DriverGoogleResponse
import ph.mabinay.mabigo.driver.domain.GateDestination
import ph.mabinay.mabigo.driver.domain.WizardStep
import ph.mabinay.mabigo.driver.tracking.OfferStore
import ph.mabinay.mabigo.driver.tracking.OnlineModeStore
import ph.mabinay.mabigo.driver.tracking.StopReason
import ph.mabinay.mabigo.driver.tracking.TrackingStateStore
import ph.mabinay.mabigo.driver.ui.home.HomeEvent
import ph.mabinay.mabigo.driver.ui.home.HomeViewModel
import ph.mabinay.mabigo.driver.ui.login.LoginViewModel
import ph.mabinay.mabigo.driver.ui.offer.Clock
import ph.mabinay.mabigo.driver.ui.offer.OfferViewModel
import ph.mabinay.mabigo.driver.ui.register.WizardViewModel
import java.time.LocalDate
import java.time.OffsetDateTime

private class NoLookups : LookupRepository {
    override val config = kotlinx.coroutines.flow.MutableStateFlow(AppConfig())
    override suspend fun refreshConfig() = ApiResult.Success(AppConfig())
    override suspend fun refreshLists() = ApiResult.Success(Unit)
    override fun barangays() = flowOf(listOf(Barangay(1, "Poblacion", GeoPoint(9.73, 122.92))))
    override suspend fun searchDropOffs(query: String, limit: Int) = emptyList<DropOff>()
    override suspend fun nearestBarangay(point: GeoPoint): Barangay? = null
}

@OptIn(ExperimentalCoroutinesApi::class)
class WizardViewModelTest {
    @get:Rule val main = MainDispatcherRule()

    private fun vm(account: FakeAccount) = WizardViewModel(SavedStateHandle(), account, NoLookups()).also { it.today = { LocalDate.parse("2026-11-28") } }

    @Test
    fun `new driver starts at personal details and must be 18+`() = runTest {
        val account = FakeAccount(driver(DriverStatus.Draft))
        val vm = vm(account)
        assertEquals(WizardStep.Personal, vm.uiState.value.step)
        vm.edit { it.copy(fullName = "Pedro Santos", birthdate = "2010-01-01", barangayId = 1, address = "Purok 1", emergencyName = "Maria", emergencyPhone = "0917 123 4567") }
        vm.next()
        assertTrue(vm.uiState.value.errors.containsKey("birthdate"))
        assertTrue(account.profileUpdates.isEmpty())

        vm.edit { it.copy(birthdate = "1990-01-01") }
        vm.next()
        assertEquals("saved on the server after the step", "Pedro Santos", account.profileUpdates.single()["full_name"]?.content)
        assertEquals(WizardStep.Vehicle, vm.uiState.value.step)
    }

    @Test
    fun `expired license date is refused before calling the API`() = runTest {
        val vm = vm(FakeAccount(driver(DriverStatus.Draft)))
        vm.goTo(WizardStep.License)
        vm.edit { it.copy(licenseNo = "N01-23", licenseExpiresAt = "2026-11-28") }
        vm.next()
        assertTrue(vm.uiState.value.errors.containsKey("license_expires_at"))
    }

    @Test
    fun `PROFILE_INCOMPLETE jumps to the photo that is missing`() = runTest {
        val account = FakeAccount(driver(DriverStatus.Draft))
        account.submitResult = ApiResult.Failure(apiError(422, "PROFILE_INCOMPLETE", errors = """{"documents.license_back":["License back photo is required."]}"""))
        val vm = vm(account)
        vm.goTo(WizardStep.Review)
        vm.next()
        assertEquals(WizardStep.Photos, vm.uiState.value.step)
        assertEquals(setOf("license_back"), vm.uiState.value.highlightDocuments)
    }

    @Test
    fun `submit goes to waiting`() = runTest {
        val vm = vm(FakeAccount(driver(DriverStatus.Draft)))
        vm.goTo(WizardStep.Review)
        vm.next()
        assertEquals(GateDestination.Waiting, vm.uiState.value.destination)
    }

    @Test
    fun `approved driver is warned before changing the plate`() = runTest {
        val account = FakeAccount(driver(DriverStatus.Approved).copy(vehicle = ph.mabinay.mabigo.driver.data.VehicleDto(ph.mabinay.mabigo.core.model.VehicleType.HabalHabal, plateNo = "ABC 123")))
        val vm = WizardViewModel(SavedStateHandle(mapOf(WizardViewModel.ARG_STEP to "Vehicle")), account, NoLookups())
        vm.edit { it.copy(plateNo = "XYZ 999") }
        vm.next()
        assertTrue(vm.uiState.value.confirmSensitive)
        assertTrue(account.profileUpdates.isEmpty())
        vm.confirmSensitive()
        assertEquals("XYZ 999", account.profileUpdates.single()["plate_no"]?.content)
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModelTest {
    @get:Rule val main = MainDispatcherRule()

    private val tracking = TrackingStateStore()
    private val dataStore = tempDataStore()

    private fun vm(account: FakeAccount, availability: FakeAvailability = FakeAvailability(), device: FakeDevice = FakeDevice(), rides: FakeRides = FakeRides()) =
        HomeViewModel(account, availability, rides, FakeLocationClient(), device, tracking, OnlineModeStore(dataStore), SettingsStore(dataStore), FakeNetwork(), FakeRealtime())

    private fun HomeViewModel.nextEvent() = runBlocking { withTimeout(2_000) { events.first() } }

    @Test
    fun `not approved driver is sent back through the gate`() = runTest {
        val vm = vm(FakeAccount(driver(DriverStatus.Pending)))
        assertEquals(HomeEvent.Gate(GateDestination.Waiting), vm.nextEvent())
    }

    @Test
    fun `tracking resumes when the app is reopened during a ride, but never when idle`() = runTest {
        val onRide = vm(FakeAccount(driver(DriverStatus.Approved)), rides = FakeRides().apply { active = ride() })
        assertEquals(HomeEvent.StartService, onRide.nextEvent())

        val noPermission = vm(FakeAccount(driver(DriverStatus.Approved)), device = FakeDevice(LocationPermissionStatus.Denied), rides = FakeRides().apply { active = ride() })
        assertEquals(HomeEvent.OpenTrip(ride().id), noPermission.nextEvent())
    }

    @Test
    fun `go online asks permissions then starts the service only after the API said yes`() = runTest {
        val availability = FakeAvailability()
        val vm = vm(FakeAccount(), availability, FakeDevice(permission = LocationPermissionStatus.Denied))
        vm.toggleOnline()
        assertEquals(HomeEvent.RequestLocationPermission, vm.nextEvent())
        vm.onPermission(LocationPermissionStatus.Precise)
        assertEquals(HomeEvent.RequestNotificationPermission, vm.nextEvent())
        vm.onNotificationsAnswered()
        assertEquals(HomeEvent.StartService, vm.nextEvent())
        assertEquals(1, availability.onlineCalls)
        assertEquals("battery guide shown once", HomeEvent.ShowBatteryGuide, vm.nextEvent())
    }

    @Test
    fun `NOT_APPROVED when going online does not start the service`() = runTest {
        val availability = FakeAvailability().apply { onlineResult = ApiResult.Failure(apiError(403, "NOT_APPROVED", "Your account is not approved yet.")) }
        val account = FakeAccount()
        val vm = vm(account, availability)
        account.me = driver(DriverStatus.Pending)
        vm.toggleOnline()
        assertEquals(HomeEvent.RequestNotificationPermission, vm.nextEvent())
        vm.onNotificationsAnswered()
        assertEquals(HomeEvent.Gate(GateDestination.Waiting), vm.nextEvent())
        assertEquals(UiText.Raw("Your account is not approved yet."), vm.uiState.value.message)
    }

    @Test
    fun `heartbeat stop (SUSPENDED) leads to the suspended screen`() = runTest {
        val account = FakeAccount()
        val vm = vm(account)
        account.me = driver(DriverStatus.Suspended)
        tracking.update { it.copy(running = false, stopReason = StopReason.Suspended) }
        assertEquals(HomeEvent.Gate(GateDestination.Suspended), vm.nextEvent())
        assertNull(tracking.state.value.stopReason)
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class OfferViewModelTest {
    @get:Rule val main = MainDispatcherRule(StandardTestDispatcher())
    private val t0 = OffsetDateTime.parse("2026-11-28T10:00:00+08:00").toInstant().toEpochMilli()

    private fun setup(rides: FakeRides = FakeRides()): Pair<OfferViewModel, OfferStore> {
        val store = OfferStore().apply { show(offer(expiresAt = "2026-11-28T10:00:20+08:00"), t0) }
        var now = t0
        val vm = OfferViewModel(store, rides).also { it.clock = Clock { now } }
        main.dispatcher.scheduler.runCurrent()
        return vm to store
    }

    @Test
    fun `countdown and accept`() {
        val (vm, store) = setup()
        assertEquals(20, vm.uiState.value.secondsLeft)
        vm.accept()
        main.dispatcher.scheduler.runCurrent()
        assertEquals(7L, vm.uiState.value.acceptedRideId)
        assertNull(store.current.value)
    }

    @Test
    fun `second driver gets Already taken`() {
        val rides = FakeRides().apply { acceptResult = ApiResult.Failure(apiError(409, "ALREADY_TAKEN")) }
        val (vm, _) = setup(rides)
        vm.accept()
        main.dispatcher.scheduler.runCurrent()
        assertEquals(UiText.Res(R.string.offer_taken), vm.uiState.value.closedMessage)
        assertNull(vm.uiState.value.acceptedRideId)
    }

    @Test
    fun `RideTaken event closes the card with Already taken`() {
        val (vm, store) = setup()
        store.close(7, "taken")
        main.dispatcher.scheduler.runCurrent()
        assertEquals(UiText.Res(R.string.offer_taken), vm.uiState.value.closedMessage)
        vm.accept()
        main.dispatcher.scheduler.runCurrent()
        assertNull("no accept after it was taken", vm.uiState.value.acceptedRideId)
    }

    @Test
    fun `timeout shows expired and decline tells the API`() {
        val rides = FakeRides()
        val store = OfferStore().apply { show(offer(expiresAt = "2026-11-28T10:00:20+08:00"), t0) }
        var now = t0
        val vm = OfferViewModel(store, rides).also { it.clock = Clock { now } }
        main.dispatcher.scheduler.runCurrent()
        now = t0 + 21_000
        vm.tick()
        assertEquals(0, vm.uiState.value.secondsLeft)
        assertEquals(UiText.Res(R.string.offer_expired), vm.uiState.value.closedMessage)

        val store2 = OfferStore().apply { show(offer(), t0) }
        val vm2 = OfferViewModel(store2, rides).also { it.clock = Clock { t0 } }
        main.dispatcher.scheduler.runCurrent()
        vm2.decline()
        main.dispatcher.scheduler.runCurrent()
        assertEquals(listOf(7L), rides.declined)
        assertTrue(vm2.uiState.value.finished)
        assertFalse(store2.current.value != null)
    }
}


@OptIn(ExperimentalCoroutinesApi::class)
class LoginGoogleTest {
    @get:Rule val main = MainDispatcherRule()

    @Test
    fun `a linked Google account logs in directly`() = runTest {
        val account = FakeAccount(driver(DriverStatus.Approved))
        account.googleResult = ApiResult.Success(DriverGoogleResponse(linked = true, token = "t", driver = account.me))
        val vm = LoginViewModel(account, NoLookups(), FakeNetwork())
        vm.onGoogleResult(GoogleSignInResult.Token("id-token"))
        assertTrue(vm.uiState.value.destination != null)
    }

    @Test
    fun `an unknown Google account still needs the SMS code, which links it`() = runTest {
        val account = FakeAccount(driver(DriverStatus.Draft))
        val vm = LoginViewModel(account, NoLookups(), FakeNetwork())
        vm.onGoogleResult(GoogleSignInResult.Token("id-token"))
        assertNull(vm.uiState.value.destination)

        vm.onPhoneChange("09171234567")
        vm.requestCode()
        vm.onCodeChange("123456")
        assertEquals("id-token", account.verifiedWithGoogle)
        assertTrue(vm.uiState.value.destination != null)
    }

    @Test
    fun `without SMS a new driver signs in with Google and the typed number`() = runTest {
        val account = FakeAccount(driver(DriverStatus.Draft))
        account.googleResult = ApiResult.Success(DriverGoogleResponse(linked = false, phoneRequired = true, email = "pedro@gmail.com"))
        val vm = LoginViewModel(account, NoLookups(), FakeNetwork())
        vm.onGoogleResult(GoogleSignInResult.Token("id-token"))
        assertTrue(vm.uiState.value.googleNeedsPhone)
        assertNull(vm.uiState.value.destination)

        vm.continueWithGooglePhone() // no number yet
        assertTrue(vm.uiState.value.phoneError != null)

        account.googleResult = ApiResult.Success(DriverGoogleResponse(linked = true, token = "t", driver = account.me))
        vm.onPhoneChange("09171234567")
        vm.continueWithGooglePhone()
        assertEquals("09171234567", account.googlePhone?.filter(Char::isDigit))
        assertTrue(vm.uiState.value.destination != null)
    }
}
