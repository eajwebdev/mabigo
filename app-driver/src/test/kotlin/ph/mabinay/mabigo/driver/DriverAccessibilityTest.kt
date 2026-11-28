package ph.mabinay.mabigo.driver

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ph.mabinay.mabigo.core.designsystem.theme.MabiColors
import ph.mabinay.mabigo.core.designsystem.theme.MabiGoTheme
import ph.mabinay.mabigo.core.model.DriverStatus
import ph.mabinay.mabigo.core.model.RideStatus
import ph.mabinay.mabigo.core.network.SosDelivery
import ph.mabinay.mabigo.core.network.model.PassengerDto
import ph.mabinay.mabigo.core.network.model.RidePointDto
import ph.mabinay.mabigo.core.ui.SosScreen
import ph.mabinay.mabigo.driver.data.ProfileDto
import ph.mabinay.mabigo.driver.data.StatsDto
import ph.mabinay.mabigo.driver.data.VehicleDto
import ph.mabinay.mabigo.driver.tracking.OfferRinger
import ph.mabinay.mabigo.driver.tracking.OfferState
import ph.mabinay.mabigo.driver.ui.home.HomeScreen
import ph.mabinay.mabigo.driver.ui.home.HomeUiState
import ph.mabinay.mabigo.driver.ui.login.LoginScreen
import ph.mabinay.mabigo.driver.ui.login.LoginUiState
import ph.mabinay.mabigo.driver.ui.offer.OfferScreen
import ph.mabinay.mabigo.driver.ui.offer.OfferUiState
import ph.mabinay.mabigo.driver.ui.profile.AboutScreen
import ph.mabinay.mabigo.driver.ui.trip.TripScreen
import ph.mabinay.mabigo.driver.ui.trip.TripUiState
import java.time.OffsetDateTime

/** Prompt 10: main driver screens at font scale 1.3, 48 dp targets, labels; SOS + pickup verification. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w360dp-h780dp-xhdpi")
class DriverAccessibilityTest {
    @get:Rule val compose = createComposeRule()

    private val density get() = ApplicationProvider.getApplicationContext<android.content.Context>().resources.displayMetrics.density

    private fun check(name: String, content: @Composable () -> Unit) {
        compose.setContent { MabiGoTheme { FontScale(1.3f) { content() } } }
        compose.waitForIdle()
        compose.onAllNodes(isRoot()).onLast().captureRoboImage("build/outputs/roborazzi/driver_${name}_font130.png")
        val clipped = A11yChecks.clippedTexts(compose)
        val small = A11yChecks.smallTargets(compose, density)
        val unlabelled = A11yChecks.unlabelled(compose)
        assertTrue("$name: clipped text at 1.3x: $clipped", clipped.isEmpty())
        assertTrue("$name: touch targets under 48 dp: $small", small.isEmpty())
        assertTrue("$name: controls without a label: $unlabelled", unlabelled.isEmpty())
    }

    private val approved = driver(DriverStatus.Approved).copy(
        phone = "+639171234567",
        profile = ProfileDto("Pedro Santos", "1990-05-01", 1, "Poblacion", "Purok 3", "Maria Santos", "+639181234567", true, true),
        vehicle = VehicleDto(ph.mabinay.mabigo.core.model.VehicleType.HabalHabal, "ABC 1234", null, "Honda TMX", "Red"),
    )

    @Test
    fun login_at_1_3x() = check("login") { LoginScreen(LoginUiState(phone = "0917 123 4567", codeSent = true, code = "12"), {}, {}, {}, {}, {}) }

    @Test
    fun home_online_at_1_3x() = check("home_online") {
        HomeScreen(HomeUiState(self = approved, online = true, stats = StatsDto(4, 180.0, ratingAvg = 4.8, ratingCount = 21)), {}, {}, {}, {}, {}, {})
    }

    @Test
    fun offer_at_1_3x() = check("offer") {
        OfferScreen(
            OfferUiState(loading = false, secondsLeft = 14, offer = offer().copy(pickup = RidePointDto(9.73, 122.92, address = "Poblacion, Mabinay", details = "Near the chapel"),
                dropoff = RidePointDto(9.74, 122.93, label = "Mabinay Public Market"), passengerCount = 2, distanceToPickupKm = 1.2, fareEstimate = 45.0)),
            {}, {}, {},
        )
    }

    @Test
    fun trip_shows_passenger_name_and_sos_at_1_3x() {
        val now = OffsetDateTime.parse("2026-11-28T10:02:30+08:00").toInstant().toEpochMilli()
        val r = ride(RideStatus.Arrived, "2026-11-28T10:00:00+08:00", "2026-11-28T10:05:00+08:00").copy(
            pickup = RidePointDto(9.73, 122.92, address = "Poblacion", details = "Chapel"), dropoff = RidePointDto(9.74, 122.93, label = "Market"),
            passenger = PassengerDto("Juan Dela Cruz", "+639171234567"), statusLabel = "Driver arrived",
        )
        check("trip") { TripScreen(TripUiState(ride = r, now = now, isOnline = false, gpsEnabled = false), {}, {}, {}, {}, {}, {}, map = { Box(it.background(MabiColors.Line)) }) }
        compose.onNodeWithText("Juan Dela Cruz").assertExists()
        compose.onNodeWithText("Hold 2 seconds for SOS").assertExists()
        compose.onNodeWithText("No internet connection").assertExists()
    }

    @Test
    fun trip_load_error_has_retry() {
        compose.setContent { MabiGoTheme { TripScreen(TripUiState(loadError = ph.mabinay.mabigo.core.ui.UiText.Res(ph.mabinay.mabigo.core.ui.R.string.error_server)), {}, {}, {}, {}, {}, {}, map = { Box(it) }) } }
        compose.onNodeWithText("The MabiGo server had a problem. Please try again in a moment.").assertExists()
    }

    @Test
    fun driver_sos_screen_at_1_3x() = check("sos_queued") {
        SosScreen(SosDelivery.Sending(7, 2, waitingForNetwork = true), hotline = "0917 000 0000", emergencyNumber = "911") {}
    }

    @Test
    fun about_has_privacy_and_terms_at_1_3x() {
        check("about") { AboutScreen(onBack = {}, privacyUrl = "https://mabigo.example/privacy", termsUrl = "https://mabigo.example/terms") }
        compose.onNodeWithText("Privacy policy").assertExists()
        compose.onNodeWithText("Terms of use").assertExists()
    }

    @Test
    fun offer_ring_runs_until_answered_closed_or_timed_out() {
        val o = offer().copy(timeoutSeconds = 20)
        assertEquals(1_000L + 20_000, OfferRinger.ringUntilMillis(OfferState(o, 1_000)))
        assertNull("accepted", OfferRinger.ringUntilMillis(OfferState(o, 1_000, silenced = true)))
        assertNull("already taken", OfferRinger.ringUntilMillis(OfferState(o, 1_000, closedReason = "taken")))
        assertNull("declined / cleared", OfferRinger.ringUntilMillis(null))
    }
}
