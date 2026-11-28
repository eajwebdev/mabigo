package ph.mabinay.mabigo.driver

import android.content.Context
import android.net.Uri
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
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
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
import org.robolectric.annotation.GraphicsMode
import ph.mabinay.mabigo.core.database.MabiGoDatabase
import ph.mabinay.mabigo.core.datastore.TokenStore
import ph.mabinay.mabigo.core.model.AppVariant
import ph.mabinay.mabigo.core.model.DriverStatus
import ph.mabinay.mabigo.core.model.GeoPoint
import ph.mabinay.mabigo.core.model.LocationFix
import ph.mabinay.mabigo.core.model.MabiGoEnvironment
import ph.mabinay.mabigo.core.model.ReverbConfig
import ph.mabinay.mabigo.core.model.VehicleType
import ph.mabinay.mabigo.core.network.ApiResult
import ph.mabinay.mabigo.core.network.AuthEvents
import ph.mabinay.mabigo.core.network.error.ApiError
import ph.mabinay.mabigo.core.network.interceptor.AuthInterceptor
import ph.mabinay.mabigo.core.network.interceptor.DefaultHeadersInterceptor
import ph.mabinay.mabigo.core.realtime.PusherRealtimeClient
import ph.mabinay.mabigo.core.realtime.SanctumChannelAuthorizer
import ph.mabinay.mabigo.driver.data.DefaultAvailability
import ph.mabinay.mabigo.driver.data.DefaultDriverAccount
import ph.mabinay.mabigo.driver.data.DefaultDriverRides
import ph.mabinay.mabigo.driver.data.DriverApi
import ph.mabinay.mabigo.driver.data.DriverEvent
import ph.mabinay.mabigo.driver.data.RealtimeDriverEventSource
import ph.mabinay.mabigo.driver.data.TripStep
import ph.mabinay.mabigo.driver.domain.WizardStep
import ph.mabinay.mabigo.driver.tracking.ApiLocationBatch
import ph.mabinay.mabigo.driver.tracking.LocationBatchApi
import ph.mabinay.mabigo.driver.tracking.LocationSender
import ph.mabinay.mabigo.driver.tracking.RoomLocationQueue
import ph.mabinay.mabigo.driver.tracking.StopReason
import ph.mabinay.mabigo.driver.ui.photo.PhotoCompressor
import ph.mabinay.mabigo.driver.ui.register.WizardForm
import ph.mabinay.mabigo.driver.ui.register.WizardViewModel
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.awt.Color
import java.awt.image.BufferedImage
import java.io.File
import java.util.Collections
import java.util.concurrent.TimeUnit
import javax.imageio.ImageIO
import kotlin.random.Random

/**
 * OPT-IN end-to-end test of the driver app's data layer against the real local mabigo-api + Reverb.
 * Runs only when MABIGO_E2E_API, MABIGO_REVERB_KEY, MABIGO_PHP, MABIGO_API_DIR and MABIGO_HELPER are set.
 * Admin actions (approve / reject / expire) go through a scratch PHP helper that calls DriverApprovalService.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class LiveDriverFlowTest {
    @get:Rule val tmp = TemporaryFolder()

    private val log = Collections.synchronizedList(mutableListOf<String>())
    private val started = System.currentTimeMillis()
    private val json = Json { ignoreUnknownKeys = true; explicitNulls = false; coerceInputValues = true; isLenient = true }
    private lateinit var php: String
    private lateinit var apiDir: String
    private lateinit var helper: String

    private fun note(msg: String) { log += "+%5.1fs  %s".format((System.currentTimeMillis() - started) / 1000.0, msg) }

    @After
    fun tearDown() {
        println("---- live driver flow ----")
        log.forEach(::println)
    }

    private fun helper(vararg args: String): JsonObject {
        val p = ProcessBuilder(listOf(php, helper, apiDir) + args).directory(File(apiDir)).redirectErrorStream(false)
            .apply { environment()["DB_USERNAME"] = System.getenv("DB_USERNAME") ?: "root" }.start()
        val out = p.inputStream.bufferedReader().readText()
        val err = p.errorStream.bufferedReader().readText()
        p.waitFor(120, TimeUnit.SECONDS)
        check(p.exitValue() == 0) { "helper ${args.toList()} failed: $out $err" }
        return json.parseToJsonElement(out.substring(out.indexOf('{'))).jsonObject
    }

    private fun artisan(vararg args: String): String {
        val p = ProcessBuilder(listOf(php, "artisan") + args).directory(File(apiDir)).redirectErrorStream(true)
            .apply { environment()["DB_USERNAME"] = System.getenv("DB_USERNAME") ?: "root" }.start()
        val out = p.inputStream.bufferedReader().readText()
        p.waitFor(120, TimeUnit.SECONDS)
        return out.trim()
    }

    private suspend fun waitUntil(what: String, timeoutMs: Long = 20_000, condition: suspend () -> Boolean) {
        val end = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < end) {
            if (condition()) return
            delay(200)
        }
        throw AssertionError("Timed out waiting for $what")
    }

    /** Driver side stack built from the app's real classes. */
    private inner class DriverStack(name: String, base: String, reverbKey: String) {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val env = MabiGoEnvironment(AppVariant.Driver, "e2e", 1, true, base, ReverbConfig("127.0.0.1", 8080, false, reverbKey))
        val tokens = TokenStore(tempDataStore())
        val http: OkHttpClient = OkHttpClient.Builder().addInterceptor(DefaultHeadersInterceptor(env)).addInterceptor(AuthInterceptor(tokens, AuthEvents()))
            .readTimeout(30, TimeUnit.SECONDS).build()
        val api: DriverApi = Retrofit.Builder().baseUrl(base).client(http).addConverterFactory(json.asConverterFactory("application/json".toMediaType())).build().create(DriverApi::class.java)
        val account = DefaultDriverAccount(context, api, tokens)
        val rides = DefaultDriverRides(api)
        val availability = DefaultAvailability(api)
        val db = Room.inMemoryDatabaseBuilder(context, MabiGoDatabase::class.java).allowMainThreadQueries().build()
        val queue = RoomLocationQueue(db.queuedLocationDao())
        val batch = ApiLocationBatch(api)
        val realtime = PusherRealtimeClient(env, SanctumChannelAuthorizer(http, env), FakeNetwork())
        val events = RealtimeDriverEventSource(realtime, json)
        val label = name
    }

    private fun jpeg(dir: File, name: String, color: Color): File {
        val img = BufferedImage(2400, 1800, BufferedImage.TYPE_INT_RGB)
        val g = img.createGraphics()
        g.color = color
        g.fillRect(0, 0, 2400, 1800)
        g.color = Color.WHITE
        g.fillRect(200, 200, 2000, 1400)
        g.dispose()
        return File(dir, "$name.jpg").also { ImageIO.write(img, "jpg", it) }
    }

    @Test
    fun registration_approval_tracking_offers_rejection_and_license_expiry() = runBlocking {
        val base = System.getenv("MABIGO_E2E_API")
        val reverbKey = System.getenv("MABIGO_REVERB_KEY")
        assumeTrue("live E2E env not set", !base.isNullOrBlank() && !reverbKey.isNullOrBlank() && System.getenv("MABIGO_HELPER") != null)
        php = System.getenv("MABIGO_PHP")!!
        apiDir = System.getenv("MABIGO_API_DIR")!!
        helper = System.getenv("MABIGO_HELPER")!!
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val a = DriverStack("A", base!!, reverbKey!!)
        val center = GeoPoint(9.7296, 122.9237)

        try {
            // ---------- 1. New driver: OTP login (debug_code in local debug only) ----------
            val phone = "0998" + Random.nextInt(1_000_000, 9_999_999)
            val otp = (a.account.requestOtp(phone) as ApiResult.Success).data
            val code = checkNotNull(otp.debugCode) { "APP_DEBUG must be on for the live test" }
            val me = a.account.verifyOtp(phone, code)
            assertTrue("verify: $me", me is ApiResult.Success)
            val driverId = (me as ApiResult.Success).data.id
            assertEquals(DriverStatus.Draft, me.data.status)
            note("1. OTP login OK, new driver $driverId (draft)")

            // ---------- 2. Wizard steps saved on the server (same field mapping as the app) ----------
            val vm = WizardViewModel(androidx.lifecycle.SavedStateHandle(), a.account, NoopLookups)
            val form = WizardForm(
                fullName = "E2E Android Driver", birthdate = "1990-01-01", barangayId = barangayId(a), address = "Purok 1",
                emergencyName = "E2E Contact", emergencyPhone = "09171234567", vehicleType = VehicleType.HabalHabal,
                plateNo = "E2E " + Random.nextInt(100, 999), make = "Honda", color = "Red",
                licenseNo = "E2E-" + Random.nextInt(100_000, 999_999), licenseExpiresAt = "2029-12-31",
                consentTracking = true, consentPrivacy = true,
            )
            for (step in listOf(WizardStep.Personal, WizardStep.Vehicle, WizardStep.License, WizardStep.Consent)) {
                val r = a.account.updateProfile(vm.fieldsFor(step, form))
                assertTrue("save $step: $r", r is ApiResult.Success)
            }
            note("2. profile saved in 4 steps")

            // ---------- 3. Photos: compress (1600 px JPEG 80) + upload with progress ----------
            val required = a.account.self.value!!.requiredDocuments
            for ((i, type) in required.withIndex()) {
                val src = jpeg(tmp.root, "src-$type", Color(30 * i, 80, 160))
                val out = PhotoCompressor.compress(a.context, Uri.fromFile(src), File(tmp.root, "up-$type.jpg"))
                val progress = mutableListOf<Float>()
                val up = a.account.uploadDocument(type, out) { progress += it }
                assertTrue("upload $type: $up", up is ApiResult.Success)
                assertEquals(1f, progress.last())
            }
            assertTrue(a.account.self.value!!.missingDocuments.isEmpty())
            note("3. uploaded ${required.size} photos: $required")

            // ---------- 4. Submit -> pending; going online refused (NOT_APPROVED) ----------
            assertEquals(DriverStatus.Pending, (a.account.submit() as ApiResult.Success).data.status)
            val refused = a.availability.goOnline(null)
            assertTrue("NOT_APPROVED expected: $refused", refused is ApiResult.Failure && refused.error is ApiError.NotApproved)
            note("4. submitted; POST /driver/online -> 403 NOT_APPROVED")

            // ---------- 5. Admin approves (DriverApprovalService) -> can go online ----------
            note("5. approve: " + helper("approve", "$driverId"))
            val approved = (a.account.refresh() as ApiResult.Success).data
            assertTrue(approved.status == DriverStatus.Approved && approved.canGoOnline)
            assertTrue(a.availability.goOnline(LocationFix(center, 8f, null, null, System.currentTimeMillis())) is ApiResult.Success)

            // ---------- 6. Queue (Room) -> batch sender -> drivers.location moves ----------
            val sender = LocationSender(a.queue, a.batch)
            val p1 = GeoPoint(9.7301, 122.9241)
            a.queue.add(LocationFix(p1, 6f, 45f, 4f, System.currentTimeMillis()), null)
            val sent = sender.sendOnce()
            assertTrue("sent: $sent", sent is LocationSender.Outcome.Sent && sent.response.stored == 1)
            val state = helper("driver-state", "$driverId")
            assertEquals(p1.latitude, state["lat"]!!.jsonPrimitive.content.toDouble(), 1e-6)
            note("6. online; location sent -> DB drivers.location=${state["lat"]},${state["lng"]} at ${state["location_at"]} (live map source)")

            // ---------- 7. Offers over Reverb; second driver gets ALREADY_TAKEN ----------
            val events = Collections.synchronizedList(mutableListOf<DriverEvent>())
            scope.launch { a.events.events(driverId).collect { events += it; note("   socket: $it".take(160)) } }
            delay(2_000) // subscription
            val sim = helper("sim-token")
            val b = DriverStack("B", base, reverbKey)
            b.tokens.save(sim["token"]!!.jsonPrimitive.content)
            assertTrue(b.availability.goOnline(LocationFix(p1, 8f, null, null, System.currentTimeMillis())) is ApiResult.Success)
            b.queue.add(LocationFix(GeoPoint(p1.latitude + 0.0002, p1.longitude), 6f, null, null, System.currentTimeMillis()), null)
            LocationSender(b.queue, b.batch).sendOnce()

            val guest = GuestHttp(base)
            val rideId = guest.book(p1)
            note("7. passenger booked ride $rideId")
            waitUntil("RideOffered over Reverb") { events.any { it is DriverEvent.Offered && it.offer.rideId == rideId } }
            note("   offer arrived on private-driver.$driverId")
            val accepted = a.rides.accept(rideId)
            assertTrue("accept A: $accepted", accepted is ApiResult.Success)
            val second = b.rides.accept(rideId)
            assertTrue("B must not get the ride: $second", second is ApiResult.Failure)
            val code2 = (second as ApiResult.Failure).error.code
            note("   A accepted; B -> $code2")
            assertEquals("ALREADY_TAKEN", code2)
            b.availability.goOffline()

            // ---------- 8. 2 minutes "airplane mode": queue while sending fails, then flush in order ----------
            // The API keeps trip breadcrumbs recorded after acceptance, so this runs in real time (~2 min).
            val since = System.currentTimeMillis() - 1_000
            var airplane = true
            val flaky = LocationBatchApi { pts, at -> if (airplane) ApiResult.Failure(ApiError.Network) else a.batch.send(pts, at) }
            val offlineSender = LocationSender(a.queue, flaky)
            repeat(31) { i ->
                a.queue.add(LocationFix(GeoPoint(p1.latitude + i * 0.00008, p1.longitude), 6f, 0f, 2.2f, System.currentTimeMillis()), rideId)
                if (i % 5 == 0) assertTrue(offlineSender.sendOnce() is LocationSender.Outcome.Failed)
                if (i < 30) delay(4_000)
            }
            assertEquals("nothing lost while offline", 31, a.queue.oldest(100).size)
            airplane = false
            val flushed = offlineSender.drain()
            assertTrue("flush: $flushed", flushed is LocationSender.Outcome.Sent)
            val pts = helper("points", "$driverId", "$since")
            val rideTimes = pts["ride_locations"]!!.jsonArray.map { it.jsonPrimitive.content }
            val parsed = rideTimes.map { java.time.LocalDateTime.parse(it.replace(' ', 'T')) }
            assertEquals("all 31 breadcrumb points stored", 31, parsed.size)
            assertEquals("in order", parsed.sorted(), parsed)
            val maxGap = parsed.zipWithNext { x, y -> java.time.Duration.between(x, y).seconds }.max()
            assertTrue("no gap (max $maxGap s)", maxGap <= 5)
            note("8. airplane 2 min: 31 points queued, flushed in order, ride_locations=${parsed.size}, max gap ${maxGap}s")

            for (s in listOf(TripStep.Arrived, TripStep.Start, TripStep.Complete)) assertTrue(a.rides.step(rideId, s) is ApiResult.Success)
            note("   trip completed")

            // ---------- 9. Rejected document -> reason -> re-upload only that photo -> resubmit ----------
            note("9. reject: " + helper("reject-doc", "$driverId", "license_back", "Blurry"))
            val resub = (a.account.refresh() as ApiResult.Success).data
            assertEquals(DriverStatus.Resubmit, resub.status)
            assertEquals("Blurry", resub.document("license_back")!!.rejectReason)
            assertEquals(listOf("license_back"), resub.rejectedDocuments)
            // Heartbeat: tracking stops with NOT_APPROVED on the next batch.
            a.queue.add(LocationFix(p1, 6f, null, null, System.currentTimeMillis()), null)
            assertEquals(LocationSender.Outcome.Stop(StopReason.NotApproved), sender.sendOnce())
            val fixed = PhotoCompressor.compress(a.context, Uri.fromFile(jpeg(tmp.root, "retake", Color.DARK_GRAY)), File(tmp.root, "retake-up.jpg"))
            assertTrue(a.account.uploadDocument("license_back", fixed) {} is ApiResult.Success)
            assertEquals(DriverStatus.Pending, (a.account.submit() as ApiResult.Success).data.status)
            note("   driver saw 'Blurry', re-uploaded license_back only, resubmitted -> pending; heartbeat stopped with NOT_APPROVED")

            // ---------- 10. License expiry -> auto-suspended on the next call ----------
            helper("approve", "$driverId")
            assertTrue(a.availability.goOnline(null) is ApiResult.Success)
            note("10. expire: " + helper("expire-license", "$driverId") + " / license-check: " + artisan("mabigo:license-check").lines().lastOrNull())
            val afterExpiry = a.availability.goOnline(null)
            assertTrue("suspended: $afterExpiry", afterExpiry is ApiResult.Failure)
            val stopCode = (afterExpiry as ApiResult.Failure).error.code
            assertTrue("SUSPENDED or LICENSE_EXPIRED, got $stopCode", stopCode == "SUSPENDED" || stopCode == "LICENSE_EXPIRED")
            val finalSelf = (a.account.refresh() as ApiResult.Success).data
            note("    next call -> $stopCode; driver status=${finalSelf.status} reason=${finalSelf.statusReason}")
            assertEquals(DriverStatus.Suspended, finalSelf.status)
        } finally {
            scope.cancel()
            a.realtime.disconnect()
            a.db.close()
        }
    }

    private suspend fun barangayId(s: DriverStack): Long {
        val r = Request.Builder().url(s.env.apiBaseUrl + "barangays").header("Authorization", "Bearer " + s.tokens.currentToken()).header("Accept", "application/json").build()
        s.http.newCall(r).execute().use { resp -> return json.parseToJsonElement(resp.body.string()).jsonObject["data"]!!.jsonArray.first().jsonObject["id"]!!.jsonPrimitive.long }
    }

    /** Passenger side as plain HTTP (the passenger app has its own live test). */
    private inner class GuestHttp(private val base: String) {
        private val http = OkHttpClient()
        private var token = ""

        private fun post(path: String, body: String): JsonObject {
            val r = Request.Builder().url(base + path).header("Accept", "application/json").apply { if (token.isNotEmpty()) header("Authorization", "Bearer $token") }
                .post(body.toRequestBody("application/json".toMediaType())).build()
            http.newCall(r).execute().use { resp ->
                val text = resp.body.string()
                check(resp.isSuccessful) { "POST $path: ${resp.code} $text" }
                return json.parseToJsonElement(text).jsonObject
            }
        }

        fun book(at: GeoPoint): Long {
            val phone = "0999" + Random.nextInt(1_000_000, 9_999_999)
            token = post("guest/session", """{"device_uuid":"${java.util.UUID.randomUUID()}","name":"E2E Guest","phone":"$phone"}""")["token"]!!.jsonPrimitive.content
            val ride = post("rides", """{"vehicle_type":"habal_habal","pickup_lat":${at.latitude},"pickup_lng":${at.longitude},"pickup_address":"E2E","dropoff_lat":${at.latitude + 0.01},"dropoff_lng":${at.longitude + 0.01},"passenger_count":1,"note":"automated test"}""")
            return ride["data"]!!.jsonObject["id"]!!.jsonPrimitive.long
        }
    }
}

private object NoopLookups : ph.mabinay.mabigo.core.database.repository.LookupRepository {
    override val config = kotlinx.coroutines.flow.MutableStateFlow(ph.mabinay.mabigo.core.model.AppConfig())
    override suspend fun refreshConfig() = ApiResult.Success(ph.mabinay.mabigo.core.model.AppConfig())
    override suspend fun refreshLists() = ApiResult.Success(Unit)
    override fun barangays() = kotlinx.coroutines.flow.flowOf(emptyList<ph.mabinay.mabigo.core.model.Barangay>())
    override suspend fun searchDropOffs(query: String, limit: Int) = emptyList<ph.mabinay.mabigo.core.model.DropOff>()
    override suspend fun nearestBarangay(point: GeoPoint): ph.mabinay.mabigo.core.model.Barangay? = null
}

