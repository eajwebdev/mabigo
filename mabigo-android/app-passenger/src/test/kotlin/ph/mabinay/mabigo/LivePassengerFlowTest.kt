package ph.mabinay.mabigo

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.lifecycle.SavedStateHandle
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import ph.mabinay.mabigo.core.database.MabiGoDatabase
import ph.mabinay.mabigo.core.datastore.GuestProfileStore
import ph.mabinay.mabigo.core.datastore.SettingsStore
import ph.mabinay.mabigo.core.datastore.TokenStore
import ph.mabinay.mabigo.core.model.AppVariant
import ph.mabinay.mabigo.core.model.DropOff
import ph.mabinay.mabigo.core.model.GeoPoint
import ph.mabinay.mabigo.core.model.MabiGoEnvironment
import ph.mabinay.mabigo.core.model.ReverbConfig
import ph.mabinay.mabigo.core.model.RideStatus
import ph.mabinay.mabigo.core.model.VehicleType
import ph.mabinay.mabigo.core.network.ApiResult
import ph.mabinay.mabigo.core.network.AuthEvents
import ph.mabinay.mabigo.core.network.MabiGoApi
import ph.mabinay.mabigo.core.network.interceptor.AuthInterceptor
import ph.mabinay.mabigo.core.network.interceptor.DefaultHeadersInterceptor
import ph.mabinay.mabigo.core.realtime.PusherRealtimeClient
import ph.mabinay.mabigo.core.realtime.SanctumChannelAuthorizer
import ph.mabinay.mabigo.core.realtime.ride.ApiRideFetcher
import ph.mabinay.mabigo.core.realtime.ride.DefaultRideTracker
import ph.mabinay.mabigo.core.realtime.ride.RideTracker
import ph.mabinay.mabigo.core.realtime.ride.RideTrackerConfig
import ph.mabinay.mabigo.core.realtime.ride.RideUpdate
import ph.mabinay.mabigo.data.BookingDraftStore
import ph.mabinay.mabigo.data.BookingRequest
import ph.mabinay.mabigo.data.DefaultGuestRepository
import ph.mabinay.mabigo.data.DefaultRideRepository
import ph.mabinay.mabigo.ui.ride.RideStage
import ph.mabinay.mabigo.ui.ride.RideViewModel
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.io.File
import java.time.OffsetDateTime
import java.util.Collections
import java.util.concurrent.TimeUnit
import kotlin.random.Random

/**
 * OPT-IN end-to-end test against the real local mabigo-api + Reverb (runs only when
 * MABIGO_E2E_API, MABIGO_REVERB_KEY and MABIGO_DRIVER_TOKEN are set; see README).
 *
 * Passenger side uses the app's own code (guest repository, ride repository, RideTracker,
 * RideViewModel); the driver side is plain HTTP with an approved, online simulated driver.
 * Test guests use +63999xxxxxxx numbers and are deleted afterwards by the helper script.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class LivePassengerFlowTest {
    @get:Rule val tmp = TemporaryFolder()

    private val log = Collections.synchronizedList(mutableListOf<String>())
    private val started = System.currentTimeMillis()

    private fun note(msg: String) {
        log += "+%5.1fs  %s".format((System.currentTimeMillis() - started) / 1000.0, msg)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
        println("---- live passenger flow ----")
        log.forEach(::println)
    }

    @Test
    fun guest_books_driver_accepts_passenger_switches_to_tracking_over_reverb() = runBlocking {
        val apiBase = System.getenv("MABIGO_E2E_API")
        val reverbKey = System.getenv("MABIGO_REVERB_KEY")
        val driverToken = System.getenv("MABIGO_DRIVER_TOKEN")
        assumeTrue("live E2E env not set: skipping", !apiBase.isNullOrBlank() && !reverbKey.isNullOrBlank() && !driverToken.isNullOrBlank())
        val driverAt = GeoPoint(System.getenv("MABIGO_DRIVER_LAT")!!.toDouble(), System.getenv("MABIGO_DRIVER_LNG")!!.toDouble())
        Dispatchers.setMain(Dispatchers.Unconfined)

        // ---------------- passenger stack (app code) ----------------
        val context = ApplicationProvider.getApplicationContext<Context>()
        val env = MabiGoEnvironment(AppVariant.Passenger, "e2e", 1, true, apiBase!!, ReverbConfig("127.0.0.1", 8080, false, reverbKey!!))
        val dataStore = PreferenceDataStoreFactory.create { File(tmp.root, "e2e.preferences_pb") }
        val tokenStore = TokenStore(dataStore)
        val json = Json { ignoreUnknownKeys = true; explicitNulls = false; coerceInputValues = true; isLenient = true }
        val http = OkHttpClient.Builder()
            .addInterceptor(DefaultHeadersInterceptor(env))
            .addInterceptor(AuthInterceptor(tokenStore, AuthEvents()))
            .readTimeout(20, TimeUnit.SECONDS)
            .build()
        val api = Retrofit.Builder().baseUrl(env.apiBaseUrl).client(http)
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType())).build()
            .create(MabiGoApi::class.java)
        val db = Room.inMemoryDatabaseBuilder(context, MabiGoDatabase::class.java).allowMainThreadQueries().build()
        val guests = DefaultGuestRepository(context, api, tokenStore, GuestProfileStore(dataStore), SettingsStore(dataStore), db.barangayDao(), db.placeDao())
        val rides = DefaultRideRepository(api)
        val realtime = PusherRealtimeClient(env, SanctumChannelAuthorizer(http, env), FakeNetworkMonitor())
        val updates = Collections.synchronizedList(mutableListOf<RideUpdate>())
        val tracker = object : RideTracker {
            val real = DefaultRideTracker(realtime, ApiRideFetcher(api), json, RideTrackerConfig())
            override fun track(rideId: Long): Flow<RideUpdate> = real.track(rideId).onEach { u ->
                updates += u
                note("update ${u.describe()}")
            }
        }

        // 1. Guest session (no OTP).
        val phone = "0999" + Random.nextInt(1_000_000, 9_999_999)
        val session = guests.startSession("E2E Android Tester", phone)
        assertTrue("guest session: $session", session is ApiResult.Success)
        note("guest session OK for $phone")

        // 2. Book next to the simulated driver.
        val booking = rides.book(
            BookingRequest(
                vehicle = VehicleType.HabalHabal,
                pickup = driverAt,
                pickupAddress = "E2E pickup",
                pickupDetails = "Android E2E test",
                dropOff = DropOff.Pin(GeoPoint(driverAt.latitude + 0.01, driverAt.longitude + 0.01), "E2E drop-off"),
                passengers = 1,
                note = "automated test, please ignore",
            ),
        )
        assertTrue("booking: $booking", booking is ApiResult.Success)
        val booked = (booking as ApiResult.Success).data
        assertEquals(RideStatus.Searching, booked.ride.status)
        note("booked ride ${booked.ride.id} (${booked.ride.code}), drivers offered=${booked.driversOffered}")
        assertTrue("the simulated driver must be offered", booked.driversOffered >= 1)

        // 3. Passenger ride screen (RideViewModel) follows the ride.
        val vm = RideViewModel(
            SavedStateHandle(mapOf(RideViewModel.ARG_RIDE_ID to booked.ride.id)),
            tracker, rides, FakeLookups(), FakeLocation(fix = null), BookingDraftStore(), FakeNetworkMonitor(), ph.mabinay.mabigo.core.network.SosSender(FakeNetworkMonitor()),
        )
        waitUntil("searching stage") { vm.uiState.value.stage == RideStage.Searching }
        waitUntil("socket live on private-ride.${booked.ride.id}") { vm.uiState.value.isLive }
        note("passenger screen: Searching, socket live")

        // 4. Driver accepts (plain HTTP, driver token).
        val driver = DriverClient(env.apiBaseUrl, driverToken!!)
        driver.post("rides/${booked.ride.id}/accept").also { note("driver accept -> HTTP $it") }
        waitUntil("RideStatusChanged(accepted) over Reverb") {
            updates.any { it is RideUpdate.StatusChanged && it.payload.status == RideStatus.Accepted }
        }
        waitUntil("passenger switched to tracking") { vm.uiState.value.stage == RideStage.DriverComing }
        val card = vm.uiState.value.driver
        note("tracking: driver=${card?.name} plate=${card?.plate} lguVerified=${card?.lguVerified}")
        assertTrue("LGU Verified badge", card?.lguVerified == true)

        // 5. Driver moves: DriverLocationUpdated reaches the passenger over the socket.
        val p = GeoPoint(driverAt.latitude + 0.0005, driverAt.longitude + 0.0005)
        driver.post("driver/location", """{"points":[{"lat":${p.latitude},"lng":${p.longitude},"accuracy":5,"speed":5,"bearing":45,"recorded_at":"${OffsetDateTime.now()}"}]}""")
            .also { note("driver location -> HTTP $it") }
        waitUntil("DriverLocationUpdated over Reverb") { updates.any { it is RideUpdate.DriverMoved } }
        waitUntil("marker position updated") { vm.uiState.value.driverPosition?.let { kotlin.math.abs(it.latitude - p.latitude) < 1e-6 } == true }

        // 6. Arrived -> on trip -> completed, then the passenger rates.
        driver.post("rides/${booked.ride.id}/arrived").also { note("arrived -> HTTP $it") }
        waitUntil("arrived stage") { vm.uiState.value.stage == RideStage.DriverArrived }
        driver.post("rides/${booked.ride.id}/start").also { note("start -> HTTP $it") }
        waitUntil("on trip stage") { vm.uiState.value.stage == RideStage.OnTrip }
        driver.post("rides/${booked.ride.id}/complete").also { note("complete -> HTTP $it") }
        waitUntil("completed stage") { vm.uiState.value.stage == RideStage.Completed }

        vm.onRatingChange(5)
        vm.onCommentChange("E2E test, salamat")
        vm.submitRating()
        waitUntil("rating saved") { vm.uiState.value.rated }
        note("rated 5 stars; history has ride: " + ((rides.history(1) as? ApiResult.Success)?.data?.data?.any { it.id == booked.ride.id }))
        realtime.disconnect()
        db.close()
    }

    private fun RideUpdate.describe() = when (this) {
        is RideUpdate.Snapshot -> "Snapshot(status=${ride.status}, driver=${ride.driver?.name})"
        is RideUpdate.StatusChanged -> "SOCKET RideStatusChanged(${payload.status})"
        is RideUpdate.DriverMoved -> "SOCKET DriverLocationUpdated(${location.lat}, ${location.lng})"
        is RideUpdate.Live -> "Live(${isLive})"
        is RideUpdate.FetchFailed -> "FetchFailed(${error.code})"
    }

    private suspend fun waitUntil(what: String, timeoutMs: Long = 20_000, condition: () -> Boolean) {
        val end = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < end) {
            if (condition()) return
            kotlinx.coroutines.delay(150)
        }
        throw AssertionError("Timed out waiting for $what")
    }

    /** The driver side, as plain HTTP calls (the driver app is prompt 08). */
    private class DriverClient(private val base: String, private val token: String) {
        private val http = OkHttpClient.Builder().readTimeout(20, TimeUnit.SECONDS).build()

        fun post(path: String, body: String = "{}"): String {
            val request = Request.Builder().url(base + path)
                .header("Authorization", "Bearer $token").header("Accept", "application/json")
                .post(body.toRequestBody("application/json".toMediaType())).build()
            http.newCall(request).execute().use { r ->
                val text = r.body.string()
                check(r.isSuccessful) { "POST $path failed: HTTP ${r.code} $text" }
                return "${r.code}"
            }
        }
    }
}
