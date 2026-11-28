package ph.mabinay.mabigo

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.lifecycle.SavedStateHandle
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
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
import ph.mabinay.mabigo.core.ui.ConnectionStatus
import ph.mabinay.mabigo.data.BookingDraftStore
import ph.mabinay.mabigo.data.BookingRequest
import ph.mabinay.mabigo.data.DefaultGuestRepository
import ph.mabinay.mabigo.data.DefaultRideRepository
import ph.mabinay.mabigo.ui.ride.RideStage
import ph.mabinay.mabigo.ui.ride.RideViewModel
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.io.File
import java.net.InetSocketAddress
import java.net.Socket
import java.util.Collections
import java.util.concurrent.TimeUnit
import kotlin.random.Random

/**
 * OPT-IN acceptance test for prompt 09: "Kill the WebSocket server mid-trip -> passenger keeps
 * updating via polling, then returns to live when Reverb restarts".
 *
 * Needs the local mabigo-api running (MABIGO_E2E_API) and NO Reverb on 8080: the test starts
 * Reverb itself (`php artisan reverb:start`), kills exactly that process mid-trip and starts it
 * again. Passenger side = the app's own code (guest + ride repositories, PusherRealtimeClient,
 * DefaultRideTracker, RideViewModel); driver = the approved simulated driver over plain HTTP.
 * Env: MABIGO_E2E_API, MABIGO_REVERB_KEY, MABIGO_PHP, MABIGO_API_DIR, MABIGO_TRACKING_HELPER.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class LiveTrackingFallbackTest {
    @get:Rule val tmp = TemporaryFolder()

    private val log = Collections.synchronizedList(mutableListOf<String>())
    private val started = System.currentTimeMillis()
    private val json = Json { ignoreUnknownKeys = true; explicitNulls = false; coerceInputValues = true; isLenient = true }
    private var reverb: Process? = null
    @Volatile private var logPolls = false
    private lateinit var php: String
    private lateinit var apiDir: String

    private fun t() = (System.currentTimeMillis() - started) / 1000.0
    private fun note(msg: String) { log += "+%6.1fs  %s".format(t(), msg) }

    @After
    fun tearDown() {
        reverb?.let { stopReverb(it) }
        Dispatchers.resetMain()
        println("---- live tracking fallback ----")
        log.forEach(::println)
    }

    @Test
    fun reverb_killed_mid_trip_passenger_polls_then_returns_to_live() = runBlocking {
        val apiBase = System.getenv("MABIGO_E2E_API")
        val reverbKey = System.getenv("MABIGO_REVERB_KEY")
        val helperPath = System.getenv("MABIGO_TRACKING_HELPER")
        assumeTrue(
            "live tracking E2E env not set: skipping",
            !apiBase.isNullOrBlank() && !reverbKey.isNullOrBlank() && !helperPath.isNullOrBlank() &&
                !System.getenv("MABIGO_PHP").isNullOrBlank() && !System.getenv("MABIGO_API_DIR").isNullOrBlank(),
        )
        php = System.getenv("MABIGO_PHP")
        apiDir = System.getenv("MABIGO_API_DIR")
        check(!portOpen(8080)) { "Something already listens on 8080; this test must own the Reverb process" }
        Dispatchers.setMain(Dispatchers.Unconfined)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        try {
            reverb = startReverb()

            // ---------------- passenger stack (app code) ----------------
            val context = ApplicationProvider.getApplicationContext<Context>()
            val env = MabiGoEnvironment(AppVariant.Passenger, "e2e", 1, true, apiBase!!, ReverbConfig("127.0.0.1", 8080, false, reverbKey!!))
            val dataStore = PreferenceDataStoreFactory.create { File(tmp.root, "e2e.preferences_pb") }
            val tokenStore = TokenStore(dataStore)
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
            val updates = Collections.synchronizedList(mutableListOf<Pair<Long, RideUpdate>>())
            val tracker = object : RideTracker {
                val real = DefaultRideTracker(realtime, ApiRideFetcher(api), json, RideTrackerConfig())
                override fun track(rideId: Long): Flow<RideUpdate> = real.track(rideId).onEach { u ->
                    updates += System.currentTimeMillis() to u
                    if (u !is RideUpdate.Snapshot || logPolls) note("update ${u.describe()}")
                }
            }

            // ---------------- simulated driver (approved, online) ----------------
            val sim = helper(helperPath!!, "prepare")
            val driver = DriverClient(env.apiBaseUrl, sim["token"]!!.jsonPrimitive.content)
            val start = GeoPoint(sim["lat"]!!.jsonPrimitive.content.toDouble(), sim["lng"]!!.jsonPrimitive.content.toDouble())
            note("sim driver ${sim["driver_id"]} status=${sim["status"]} at $start")
            driver.post("driver/online", """{"lat":${start.latitude},"lng":${start.longitude},"accuracy":5}""")

            // 1. Guest books next to the driver; the driver accepts.
            val session = guests.startSession("E2E Fallback Tester", "0999" + Random.nextInt(1_000_000, 9_999_999))
            assertTrue("guest session: $session", session is ApiResult.Success)
            val booking = rides.book(
                BookingRequest(
                    vehicle = VehicleType.HabalHabal, pickup = start, pickupAddress = "E2E pickup", pickupDetails = "fallback test",
                    dropOff = DropOff.Pin(GeoPoint(start.latitude + 0.02, start.longitude), "E2E drop-off"), passengers = 1, note = "automated test",
                ),
            )
            assertTrue("booking: $booking", booking is ApiResult.Success)
            val rideId = (booking as ApiResult.Success).data.ride.id
            note("booked ride $rideId, drivers offered=${booking.data.driversOffered}")
            val vm = RideViewModel(
                SavedStateHandle(mapOf(RideViewModel.ARG_RIDE_ID to rideId)),
                tracker, rides, FakeLookups(), FakeLocation(fix = null), BookingDraftStore(), FakeNetworkMonitor(), ph.mabinay.mabigo.core.network.SosSender(FakeNetworkMonitor()),
            )
            waitUntil("socket live") { vm.uiState.value.isLive }
            driver.post("rides/$rideId/accept")
            waitUntil("tracking stage") { vm.uiState.value.stage == RideStage.DriverComing }
            note("accepted; chip=${vm.uiState.value.connection}")

            // 2. Driver moves north ~15 m every 4 s (13.5 km/h) for the whole test.
            var step = 0
            scope.launch {
                while (isActive) {
                    step++
                    val p = GeoPoint(start.latitude + step * 0.000135, start.longitude)
                    val postStart = System.currentTimeMillis()
                    runCatching {
                        driver.post("driver/location", """{"points":[{"lat":${p.latitude},"lng":${p.longitude},"accuracy":6,"speed":3.75,"bearing":0,"recorded_at":${System.currentTimeMillis()}}],"sent_at":${System.currentTimeMillis()}}""")
                    }.onFailure { note("driver post failed: ${it.message}") }
                    if (logPolls) note("driver posted point %d (%.6f) in %d ms".format(step, p.latitude, System.currentTimeMillis() - postStart))
                    delay(4_000)
                }
            }
            val socketMoves = { since: Long -> updates.count { (at, u) -> at >= since && u is RideUpdate.DriverMoved } }
            waitUntil("DriverLocationUpdated over the socket") { socketMoves(0) >= 2 }
            note("LIVE baseline: ${socketMoves(0)} socket positions, chip=${vm.uiState.value.connection}, eta=${vm.uiState.value.etaMinutes} min")
            assertEquals(ConnectionStatus.Live, vm.uiState.value.connection)

            // 3. KILL Reverb mid-trip.
            val killAt = System.currentTimeMillis()
            stopReverb(reverb!!)
            reverb = null
            note("KILLED Reverb")
            logPolls = true
            waitUntil("passenger notices the socket is down", 30_000) { !vm.uiState.value.isLive }
            val downAt = System.currentTimeMillis()
            note("passenger: socket down after %.1f s, chip=%s".format((downAt - killAt) / 1000.0, vm.uiState.value.connection))
            assertEquals(ConnectionStatus.Reconnecting, vm.uiState.value.connection)

            // Keeps getting new driver positions from GET /rides/{id} (polling every 5 s).
            val latAtKill = vm.uiState.value.driverPosition!!.latitude
            val polledPositions = mutableSetOf<Double>()
            // MABIGO_REVERB_DOWN_SECONDS (default 30): how long Reverb stays down.
            val downMs = (System.getenv("MABIGO_REVERB_DOWN_SECONDS")?.toLongOrNull() ?: 30L) * 1_000
            val pollWindowEnd = System.currentTimeMillis() + downMs
            while (System.currentTimeMillis() < pollWindowEnd) delay(500)
            updates.filter { (at, u) -> at >= killAt && u is RideUpdate.Snapshot }
                .mapNotNull { (_, u) -> (u as RideUpdate.Snapshot).ride.driverLocation?.lat }
                .filter { it > latAtKill }
                .forEach { polledPositions += it }
            val latAfterPolling = vm.uiState.value.driverPosition!!.latitude
            note(
                "POLLING: %d new driver positions via GET /rides/{id} in %d s, socket positions since kill=%d, marker moved %.0f m, chip=%s, eta=%s min"
                    .format(polledPositions.size, downMs / 1000, socketMoves(killAt), (latAfterPolling - latAtKill) * 111_195, vm.uiState.value.connection, vm.uiState.value.etaMinutes),
            )
            assertTrue("new positions by polling every 5 s", polledPositions.size >= maxOf(1L, downMs / 5_000 - 2))
            assertTrue("marker kept moving", latAfterPolling > latAtKill)
            assertEquals("no socket events while Reverb is down", 0, socketMoves(killAt))

            // 4. RESTART Reverb: back to live, socket events again.
            reverb = startReverb()
            val restartAt = System.currentTimeMillis()
            note("RESTARTED Reverb (%.1f s after the kill)".format((restartAt - killAt) / 1000.0))
            waitUntil("tracker live again", 60_000) { vm.uiState.value.isLive }
            val liveAt = System.currentTimeMillis()
            note("passenger LIVE again %.1f s after restart, chip=%s".format((liveAt - restartAt) / 1000.0, vm.uiState.value.connection))
            waitUntil("socket DriverLocationUpdated again", 60_000) { socketMoves(restartAt) >= 1 }
            val socketAt = System.currentTimeMillis()
            note("first socket position %.1f s after restart (API circuit breaker pauses broadcasts up to 30 s)".format((socketAt - restartAt) / 1000.0))
            val snapshotsBefore = updates.count { (at, u) -> at >= socketAt && u is RideUpdate.Snapshot }
            delay(12_000)
            val snapshotsLive = updates.count { (at, u) -> at >= socketAt && u is RideUpdate.Snapshot } - snapshotsBefore
            note("LIVE: %d socket positions and %d polls in the next 12 s (polling stopped)".format(socketMoves(socketAt + 1), snapshotsLive))
            assertTrue("socket keeps delivering", socketMoves(socketAt + 1) >= 2)
            assertTrue("no 5 s polling while live", snapshotsLive <= 1)
            assertEquals(ConnectionStatus.Live, vm.uiState.value.connection)
            assertTrue("back to live within 60 s", liveAt - restartAt <= 60_000)

            // 5. Finish the ride.
            scope.cancel()
            driver.post("rides/$rideId/arrived")
            driver.post("rides/$rideId/start")
            driver.post("rides/$rideId/complete")
            waitUntil("completed") { vm.uiState.value.stage == RideStage.Completed }
            note("completed; breadcrumbs=${helper(helperPath, "breadcrumbs", rideId.toString())}")
            realtime.disconnect()
            db.close()
        } finally {
            scope.cancel()
            runCatching { note("cleanup ${helper(helperPath!!, "cleanup")}") }.onFailure { note("cleanup FAILED: ${it.message}") }
        }
    }

    // ------------------------------------------------------------------ helpers

    private fun startReverb(): Process {
        val out = File(tmp.root, "reverb-${System.nanoTime()}.log")
        val p = ProcessBuilder(php, "artisan", "reverb:start", "--host=127.0.0.1", "--port=8080")
            .directory(File(apiDir)).redirectErrorStream(true).redirectOutput(out).start()
        val end = System.currentTimeMillis() + 20_000
        while (!portOpen(8080)) {
            check(p.isAlive) { "Reverb exited: ${out.readText()}" }
            check(System.currentTimeMillis() < end) { "Reverb did not start: ${out.readText()}" }
            Thread.sleep(200)
        }
        note("Reverb started ($p)") // JDK toString() shows the pid
        return p
    }

    private fun stopReverb(p: Process) {
        val pid = p.toString()
        p.destroyForcibly()
        p.waitFor(10, TimeUnit.SECONDS)
        note("Reverb pid $pid stopped (alive=${p.isAlive})")
    }

    private fun portOpen(port: Int) = runCatching { Socket().use { it.connect(InetSocketAddress("127.0.0.1", port), 300) } }.isSuccess

    private fun helper(path: String, vararg args: String): JsonObject {
        val p = ProcessBuilder(listOf(php, path, apiDir) + args).directory(File(apiDir)).start()
        val out = p.inputStream.bufferedReader().readText()
        val err = p.errorStream.bufferedReader().readText()
        p.waitFor(120, TimeUnit.SECONDS)
        check(p.exitValue() == 0) { "helper ${args.toList()} failed: $out $err" }
        return json.parseToJsonElement(out.substring(out.indexOf('{'))).jsonObject
    }

    private fun RideUpdate.describe() = when (this) {
        is RideUpdate.Snapshot -> "POLL Snapshot(${ride.status}, lat=${ride.driverLocation?.lat}, age=${ride.driverLocation?.ageSeconds}s)"
        is RideUpdate.StatusChanged -> "SOCKET RideStatusChanged(${payload.status})"
        is RideUpdate.DriverMoved -> "SOCKET DriverLocationUpdated(%.6f)".format(location.lat)
        is RideUpdate.Live -> "Live($isLive)"
        is RideUpdate.FetchFailed -> "FetchFailed(${error.code})"
    }

    private suspend fun waitUntil(what: String, timeoutMs: Long = 20_000, condition: () -> Boolean) {
        val end = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < end) {
            if (condition()) return
            delay(100)
        }
        throw AssertionError("Timed out waiting for $what")
    }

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
