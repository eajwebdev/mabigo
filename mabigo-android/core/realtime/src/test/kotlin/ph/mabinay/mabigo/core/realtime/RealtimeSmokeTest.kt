package ph.mabinay.mabigo.core.realtime

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import ph.mabinay.mabigo.core.datastore.TokenStore
import ph.mabinay.mabigo.core.model.AppVariant
import ph.mabinay.mabigo.core.model.MabiGoEnvironment
import ph.mabinay.mabigo.core.model.ReverbConfig
import ph.mabinay.mabigo.core.network.AuthEvents
import ph.mabinay.mabigo.core.network.HealthRepository
import ph.mabinay.mabigo.core.network.MabiGoApi
import ph.mabinay.mabigo.core.network.ConnectivityNetworkMonitor
import ph.mabinay.mabigo.core.network.interceptor.AuthInterceptor
import ph.mabinay.mabigo.core.realtime.dev.HealthCheck
import ph.mabinay.mabigo.core.realtime.dev.RealtimeTestViewModel
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * OPT-IN integration test of the Realtime test screen's ViewModel against a running local
 * Laravel API (php artisan serve, port 8000) and Reverb (php artisan reverb:start, port 8080).
 *
 * Runs only when MABIGO_REVERB_KEY is set. When MABIGO_PHP and MABIGO_API_DIR are set it also
 * broadcasts the `ping` event itself via `php artisan tinker`.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class RealtimeSmokeTest {

    @get:Rule
    val tmp = TemporaryFolder()

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun realtime_screen_connects_subscribes_receives_ping_and_pings_api() {
        val key = System.getenv("MABIGO_REVERB_KEY")
        assumeTrue("MABIGO_REVERB_KEY not set: skipping live Reverb test", !key.isNullOrBlank())
        Dispatchers.setMain(Dispatchers.Unconfined)

        val env = MabiGoEnvironment(
            app = AppVariant.Passenger,
            versionName = "test",
            versionCode = 1,
            isDebug = true,
            apiBaseUrl = System.getenv("MABIGO_API_BASE_URL") ?: "http://127.0.0.1:8000/api/v1/",
            reverb = ReverbConfig(System.getenv("MABIGO_REVERB_HOST") ?: "127.0.0.1", 8080, useTls = false, appKey = key!!),
        )
        val dataStore = PreferenceDataStoreFactory.create { File(tmp.root, "t.preferences_pb") }
        val okHttp = OkHttpClient.Builder()
            .addInterceptor(AuthInterceptor(TokenStore(dataStore), AuthEvents()))
            .connectTimeout(15, TimeUnit.SECONDS)
            .build()
        val api = Retrofit.Builder()
            .baseUrl(env.apiBaseUrl)
            .client(okHttp)
            .addConverterFactory(Json { ignoreUnknownKeys = true }.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(MabiGoApi::class.java)
        val realtime = PusherRealtimeClient(
            env,
            SanctumChannelAuthorizer(okHttp, env),
            ConnectivityNetworkMonitor(ApplicationProvider.getApplicationContext()),
        )
        val vm = RealtimeTestViewModel(realtime, HealthRepository(api), env)

        try {
            vm.connect()
            waitUntil("connected") { vm.uiState.value.connection is RealtimeConnectionState.Connected }

            vm.toggleSubscription()
            waitUntil("subscribed") { vm.uiState.value.log.any { "subscribed to ${RealtimeChannels.SMOKE_TEST}" in it } }

            broadcastPingIfConfigured()
            waitUntil("ping event", timeoutMs = 60_000) { vm.uiState.value.eventsReceived >= 1 }
            assertTrue(vm.uiState.value.log.any { "EVENT ping" in it && "\"ok\":true" in it })

            vm.pingApi()
            waitUntil("health ok") { vm.uiState.value.health is HealthCheck.Ok }
        } finally {
            println("---- Realtime test screen log ----")
            vm.uiState.value.log.reversed().forEach(::println)
            vm.disconnect()
        }
    }

    private fun broadcastPingIfConfigured() {
        val php = System.getenv("MABIGO_PHP") ?: return
        val apiDir = System.getenv("MABIGO_API_DIR") ?: return
        val code = "Illuminate\\Support\\Facades\\Broadcast::connection('reverb')->broadcast(['${RealtimeChannels.SMOKE_TEST}'], 'ping', ['ok' => true]);"
        val process = ProcessBuilder(php, "artisan", "tinker", "--execute", code)
            .directory(File(apiDir))
            .redirectErrorStream(true)
            .apply { environment()["DB_USERNAME"] = System.getenv("DB_USERNAME") ?: "root" }
            .start()
        val output = process.inputStream.bufferedReader().readText()
        process.waitFor(60, TimeUnit.SECONDS)
        println("tinker exit=${process.exitValue()} $output")
    }

    private fun waitUntil(what: String, timeoutMs: Long = 30_000, condition: () -> Boolean) {
        val end = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < end) {
            if (condition()) return
            Thread.sleep(200)
        }
        throw AssertionError("Timed out waiting for $what")
    }
}
