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
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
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
import ph.mabinay.mabigo.core.network.SosDelivery
import ph.mabinay.mabigo.core.network.SosSender
import ph.mabinay.mabigo.core.network.interceptor.AuthInterceptor
import ph.mabinay.mabigo.core.network.interceptor.DefaultHeadersInterceptor
import ph.mabinay.mabigo.core.realtime.PusherRealtimeClient
import ph.mabinay.mabigo.core.realtime.RealtimeChannels
import ph.mabinay.mabigo.core.realtime.RealtimeEvent
import ph.mabinay.mabigo.core.realtime.SanctumChannelAuthorizer
import ph.mabinay.mabigo.core.realtime.ride.ApiRideFetcher
import ph.mabinay.mabigo.core.realtime.ride.DefaultRideTracker
import ph.mabinay.mabigo.core.realtime.ride.RideTrackerConfig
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
 * OPT-IN acceptance test for prompt 10 "SOS reaches the admin panel within 3 s and sends the SMS".
 *
 * Passenger SOS goes through the app's own code (RideViewModel.sendSos -> SosSender ->
 * POST /rides/{id}/sos), including one SOS raised while "offline" (queued, sent when the
 * network returns). Driver SOS is the same endpoint the driver app calls, as plain HTTP with the
 * simulated driver's token. The admin panel side is a temporary admin subscribed to
 * `private-admin` (the channel the Livewire panel listens to) through the app's Reverb client.
 * The test starts and stops its own Reverb; the API must run on MABIGO_E2E_API.
 * Env: MABIGO_E2E_API, MABIGO_REVERB_KEY, MABIGO_PHP, MABIGO_API_DIR, MABIGO_SOS_HELPER.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class LiveSosTest {
    @get:Rule val tmp = TemporaryFolder()

    private val log = Collections.synchronizedList(mutableListOf<String>())
    private val started = System.currentTimeMillis()
    private val json = Json { ignoreUnknownKeys = true; explicitNulls = false; coerceInputValues = true; isLenient = true }
    private var reverb: Process? = null
    private lateinit var php: String
    private lateinit var apiDir: String

    private fun note(msg: String) { log += "+%6.1fs  %s".format((System.currentTimeMillis() - started) / 1000.0, msg) }

    @After
    fun tearDown() {
        reverb?.let { p -> p.destroyForcibly(); p.waitFor(10, TimeUnit.SECONDS); note("Reverb stopped") }
        Dispatchers.resetMain()
        println("---- live SOS ----")
        log.forEach(::println)
    }

    private class Net(online: Boolean) : ph.mabinay.mabigo.core.network.NetworkMonitor {
        val state = kotlinx.coroutines.flow.MutableStateFlow(online)
        override val isOnline: kotlinx.coroutines.flow.Flow<Boolean> = state
    }

    // The API calls the passenger "guest" (raised_by = guest).
    @Test
    fun passenger_and_driver_sos_reach_admin_within_3_s_and_send_sms() = runBlocking {
        val apiBase = System.getenv("MABIGO_E2E_API")
        val reverbKey = System.getenv("MABIGO_REVERB_KEY")
        val helperPath = System.getenv("MABIGO_SOS_HELPER")
        assumeTrue(
            "live SOS env not set: skipping",
            !apiBase.isNullOrBlank() && !reverbKey.isNullOrBlank() && !helperPath.isNullOrBlank() &&
                !System.getenv("MABIGO_PHP").isNullOrBlank() && !System.getenv("MABIGO_API_DIR").isNullOrBlank(),
        )
        php = System.getenv("MABIGO_PHP")
        apiDir = System.getenv("MABIGO_API_DIR")
        check(!portOpen(8080)) { "Something already listens on 8080; this test must own the Reverb process" }
        Dispatchers.setMain(Dispatchers.Unconfined)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val context = ApplicationProvider.getApplicationContext<Context>()
        val env = MabiGoEnvironment(AppVariant.Passenger, "e2e", 1, true, apiBase!!, ReverbConfig("127.0.0.1", 8080, false, reverbKey!!))

        try {
            reverb = startReverb()
            val prep = helper(helperPath!!, "prepare")
            val hotline = prep["hotline"]!!.jsonPrimitive.content
            val emergency = prep["emergency"]!!.jsonPrimitive.content
            val logOffset = prep["log_offset"]!!.jsonPrimitive.content
            val driver = DriverClient(env.apiBaseUrl, prep["token"]!!.jsonPrimitive.content)
            val at = GeoPoint(prep["lat"]!!.jsonPrimitive.content.toDouble(), prep["lng"]!!.jsonPrimitive.content.toDouble())
            note("prepared: sim driver ${prep["driver_id"]}, temporary LGU hotline $hotline, driver emergency contact $emergency")

            // ---- "admin panel": temporary admin on private-admin ----
            val adminTokens = TokenStore(PreferenceDataStoreFactory.create { File(tmp.root, "admin.preferences_pb") })
            adminTokens.save(prep["admin_token"]!!.jsonPrimitive.content)
            val adminHttp = OkHttpClient.Builder().addInterceptor(DefaultHeadersInterceptor(env)).addInterceptor(AuthInterceptor(adminTokens, AuthEvents())).build()
            val admin = PusherRealtimeClient(env, SanctumChannelAuthorizer(adminHttp, env), FakeNetworkMonitor())
            val adminEvents = Collections.synchronizedList(mutableListOf<Pair<Long, RealtimeEvent>>())
            admin.connect()
            scope.launch { admin.channel(RealtimeChannels.ADMIN).collect { adminEvents += System.currentTimeMillis() to it } }
            waitUntil("admin subscribed to private-admin") { adminEvents.any { it.second is RealtimeEvent.Subscribed } }
            fun sosEvents(by: String, since: Long) = adminEvents.filter { (t, e) -> t >= since && e is RealtimeEvent.Message && e.name == "SosRaised" && e.data.contains("\"raised_by\":\"$by\"") }

            // ---- passenger (app code) books; driver accepts ----
            val dataStore = PreferenceDataStoreFactory.create { File(tmp.root, "e2e.preferences_pb") }
            val tokenStore = TokenStore(dataStore)
            val http = OkHttpClient.Builder().addInterceptor(DefaultHeadersInterceptor(env)).addInterceptor(AuthInterceptor(tokenStore, AuthEvents())).readTimeout(20, TimeUnit.SECONDS).build()
            val api = Retrofit.Builder().baseUrl(env.apiBaseUrl).client(http).addConverterFactory(json.asConverterFactory("application/json".toMediaType())).build().create(MabiGoApi::class.java)
            val db = Room.inMemoryDatabaseBuilder(context, MabiGoDatabase::class.java).allowMainThreadQueries().build()
            val guests = DefaultGuestRepository(context, api, tokenStore, GuestProfileStore(dataStore), SettingsStore(dataStore), db.barangayDao(), db.placeDao())
            val rides = DefaultRideRepository(api)
            val realtime = PusherRealtimeClient(env, SanctumChannelAuthorizer(http, env), FakeNetworkMonitor())
            driver.post("driver/online", """{"lat":${at.latitude},"lng":${at.longitude},"accuracy":5}""")
            assertTrue(guests.startSession("E2E SOS Tester", "0999" + Random.nextInt(1_000_000, 9_999_999)) is ApiResult.Success)
            val booking = rides.book(
                BookingRequest(VehicleType.HabalHabal, at, "E2E pickup", "SOS test", DropOff.Pin(GeoPoint(at.latitude + 0.01, at.longitude), "E2E drop-off"), 1, "automated SOS test"),
            ) as ApiResult.Success
            val rideId = booking.data.ride.id
            val code = booking.data.ride.code!!
            val net = Net(online = true)
            val vm = RideViewModel(
                SavedStateHandle(mapOf(RideViewModel.ARG_RIDE_ID to rideId)),
                DefaultRideTracker(realtime, ApiRideFetcher(api), json, RideTrackerConfig()), rides, FakeLookups(), FakeLocation(fix = null),
                BookingDraftStore(), FakeNetworkMonitor(), SosSender(net),
            )
            driver.post("rides/$rideId/accept")
            waitUntil("passenger tracking") { vm.uiState.value.stage == RideStage.DriverComing }
            driver.post("driver/location", """{"points":[{"lat":${at.latitude + 0.0003},"lng":${at.longitude},"accuracy":6,"speed":4,"recorded_at":${System.currentTimeMillis()}}],"sent_at":${System.currentTimeMillis()}}""")
            note("ride $rideId ($code) accepted, passenger screen tracking")

            // 1. Passenger SOS (after the 2 s hold the button calls sendSos).
            val t1 = System.currentTimeMillis()
            vm.sendSos()
            waitUntil("passenger SOS screen shows Sent") { vm.uiState.value.sos is SosDelivery.Sent }
            val sent1 = System.currentTimeMillis()
            waitUntil("admin gets SosRaised(guest)", 10_000) { sosEvents("guest", t1).isNotEmpty() }
            val admin1 = sosEvents("guest", t1).first().first
            note("PASSENGER SOS: API answered in %d ms, admin panel alarm after %d ms".format(sent1 - t1, admin1 - t1))
            vm.closeSos()

            // 2. Driver SOS (same endpoint as the driver app's DriverApi.sos).
            val t2 = System.currentTimeMillis()
            driver.post("rides/$rideId/sos", """{"lat":${at.latitude + 0.0003},"lng":${at.longitude}}""")
            val sent2 = System.currentTimeMillis()
            waitUntil("admin gets SosRaised(driver)", 10_000) { sosEvents("driver", t2).isNotEmpty() }
            val admin2 = sosEvents("driver", t2).first().first
            note("DRIVER SOS: API answered in %d ms, admin panel alarm after %d ms".format(sent2 - t2, admin2 - t2))

            // 3. Passenger SOS with no signal: queued, sent as soon as the network returns.
            net.state.value = false
            val t3 = System.currentTimeMillis()
            vm.sendSos()
            waitUntil("queued while offline") { (vm.uiState.value.sos as? SosDelivery.Sending)?.waitingForNetwork == true }
            delay(3_000)
            val queuedStill = vm.uiState.value.sos is SosDelivery.Sending && sosEvents("guest", t3).isEmpty()
            val online = System.currentTimeMillis()
            net.state.value = true
            waitUntil("queued SOS sent after reconnect") { vm.uiState.value.sos is SosDelivery.Sent }
            waitUntil("admin gets the queued SOS", 10_000) { sosEvents("guest", online).isNotEmpty() }
            val admin3 = sosEvents("guest", online).first().first
            note("OFFLINE SOS: stayed queued for 3 s (no alert yet: $queuedStill), alarm %d ms after the network returned".format(admin3 - online))

            // DB + SMS (log driver): run only this ride's queued SendSms jobs.
            val alerts = helper(helperPath, "alerts", rideId.toString())["alerts"]!!.jsonArray
            note("sos_alerts rows for ride $rideId: ${alerts.map { it.jsonObject["raised_by"]!!.jsonPrimitive.content + "@" + it.jsonObject["created_at"]!!.jsonPrimitive.content }}")
            val sms = helper(helperPath, "run-sms", code, logOffset)
            val smsLines = sms["sms_log"]!!.jsonArray.map { it.jsonPrimitive.content }
            note("SendSms jobs run: ${sms["ran"]}; SMS log lines:")
            smsLines.forEach { note("   $it") }

            assertTrue("passenger SOS on the admin channel within 3 s", admin1 - t1 <= 3_000)
            assertTrue("driver SOS on the admin channel within 3 s", admin2 - t2 <= 3_000)
            assertTrue("queued SOS within 3 s of reconnecting", admin3 - online <= 3_000)
            assertTrue("offline SOS waited for the network", queuedStill)
            assertEquals(3, alerts.size)
            assertEquals("2 passenger SOS -> hotline, 1 driver SOS -> hotline + emergency contact", 4, smsLines.size)
            assertEquals(3, smsLines.count { it.contains("to $hotline") })
            assertEquals(1, smsLines.count { it.contains("to $emergency") })

            driver.post("rides/$rideId/arrived")
            driver.post("rides/$rideId/start")
            driver.post("rides/$rideId/complete")
            realtime.disconnect()
            admin.disconnect()
            db.close()
        } finally {
            scope.cancel()
            runCatching { note("cleanup ${helper(helperPath!!, "cleanup")}") }.onFailure { note("cleanup FAILED: ${it.message}") }
        }
    }

    private fun startReverb(): Process {
        val out = File(tmp.root, "reverb.log")
        val p = ProcessBuilder(php, "artisan", "reverb:start", "--host=127.0.0.1", "--port=8080").directory(File(apiDir)).redirectErrorStream(true).redirectOutput(out).start()
        val end = System.currentTimeMillis() + 20_000
        while (!portOpen(8080)) {
            check(p.isAlive) { "Reverb exited: ${out.readText()}" }
            check(System.currentTimeMillis() < end) { "Reverb did not start" }
            Thread.sleep(200)
        }
        note("Reverb started ($p)")
        return p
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

    private suspend fun waitUntil(what: String, timeoutMs: Long = 20_000, condition: () -> Boolean) {
        val end = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < end) {
            if (condition()) return
            delay(50)
        }
        throw AssertionError("Timed out waiting for $what")
    }

    private class DriverClient(private val base: String, private val token: String) {
        private val http = OkHttpClient.Builder().readTimeout(20, TimeUnit.SECONDS).build()

        fun post(path: String, body: String = "{}"): String {
            val request = Request.Builder().url(base + path).header("Authorization", "Bearer $token").header("Accept", "application/json")
                .post(body.toRequestBody("application/json".toMediaType())).build()
            http.newCall(request).execute().use { r ->
                val text = r.body.string()
                check(r.isSuccessful) { "POST $path failed: HTTP ${r.code} $text" }
                return "${r.code}"
            }
        }
    }
}
