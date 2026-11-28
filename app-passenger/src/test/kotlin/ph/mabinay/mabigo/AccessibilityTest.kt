package ph.mabinay.mabigo

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ph.mabinay.mabigo.core.designsystem.theme.MabiColors
import ph.mabinay.mabigo.core.designsystem.theme.MabiGoTheme
import ph.mabinay.mabigo.core.location.LocationPermissionStatus
import ph.mabinay.mabigo.core.model.DropOff
import ph.mabinay.mabigo.core.model.GeoPoint
import ph.mabinay.mabigo.core.model.Place
import ph.mabinay.mabigo.core.model.RideStatus
import ph.mabinay.mabigo.core.network.SosDelivery
import ph.mabinay.mabigo.core.network.model.SosResponse
import ph.mabinay.mabigo.core.ui.SosHoldButton
import ph.mabinay.mabigo.core.ui.SosScreen
import ph.mabinay.mabigo.data.BookingDraft
import ph.mabinay.mabigo.ui.about.AboutScreen
import ph.mabinay.mabigo.ui.about.AboutUiState
import ph.mabinay.mabigo.ui.home.HomeScreen
import ph.mabinay.mabigo.ui.home.HomeUiState
import ph.mabinay.mabigo.ui.ride.RideScreen
import ph.mabinay.mabigo.ui.ride.RideUiState
import ph.mabinay.mabigo.ui.welcome.WelcomeScreen
import ph.mabinay.mabigo.ui.welcome.WelcomeUiState

/**
 * Prompt 10 accessibility + safety UI: the main passenger screens at font scale 1.3 (screenshots
 * in build/outputs/roborazzi, named ..._font130.png) with no clipped text, every control at least 48 dp
 * and labelled; SOS needs a 2 s hold.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w360dp-h780dp-xhdpi")
class AccessibilityTest {
    @get:Rule val compose = createComposeRule()

    private val map: @Composable (Modifier) -> Unit = { Box(it.background(MabiColors.Line)) }
    private val density get() = ApplicationProvider.getApplicationContext<android.content.Context>().resources.displayMetrics.density

    private fun check(name: String, content: @Composable () -> Unit) {
        compose.setContent { MabiGoTheme { FontScale(1.3f) { content() } } }
        compose.waitForIdle()
        compose.onAllNodes(isRoot()).onLast().captureRoboImage("build/outputs/roborazzi/passenger_${name}_font130.png")
        val clipped = A11yChecks.clippedTexts(compose)
        val small = A11yChecks.smallTargets(compose, density)
        val unlabelled = A11yChecks.unlabelled(compose)
        assertTrue("$name: clipped text at 1.3x: $clipped", clipped.isEmpty())
        assertTrue("$name: touch targets under 48 dp: $small", small.isEmpty())
        assertTrue("$name: controls without a label: $unlabelled", unlabelled.isEmpty())
    }

    private val tracking = RideUiState(
        rideId = 7, ride = sampleRide(status = RideStatus.Accepted, driver = sampleDriver).copy(etaMinutes = 4),
        status = RideStatus.Accepted, driver = sampleDriver.copy(ratingAvg = 4.8, ratingCount = 52, vehicleMake = "Honda TMX", vehicleColor = "Red"),
        driverPosition = GeoPoint(9.73, 122.92), isLive = true,
    )

    @Test
    fun welcome_at_1_3x() = check("welcome") {
        WelcomeScreen(WelcomeUiState(name = "Juan Dela Cruz", phone = "0917 123 4567", privacyAccepted = true), null, {}, {}, {}, {}, {}, {}, {})
    }

    @Test
    fun home_at_1_3x() = check("home") {
        HomeScreen(
            state = HomeUiState(
                permission = LocationPermissionStatus.Precise, pickupLabel = "Poblacion, Mabinay, Negros Oriental",
                draft = BookingDraft(
                    pickup = GeoPoint.MABINAY_CENTER, pickupDetails = "In front of the chapel",
                    dropOff = DropOff.AtPlace(Place(1, "Mabinay Public Market", 1, null, GeoPoint(9.74, 122.93), "Poblacion")), passengers = 2,
                ),
                nearbyDrivers = 4, distanceKm = 2.4, guestName = "Juan Dela Cruz", guestPhone = "0917 123 4567",
            ),
            onRequestPermission = {}, onTurnOnGps = {}, onRetry = {}, onUseMyLocation = {}, onChooseDropOff = {}, onClearDropOff = {},
            onCancelChoosingOnMap = {}, onPickupDetailsChange = {}, onVehicleChange = {}, onPassengersChange = {}, onNoteChange = {},
            onBook = {}, onOpenHistory = {}, onOpenProfile = {}, onOpenAbout = {}, map = map,
        )
    }

    @Test
    fun ride_tracking_at_1_3x_shows_photo_plate_and_sos() {
        check("ride_tracking") { RideScreen(tracking, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, map = map) }
        compose.onNodeWithText("Plate number").assertExists()
        compose.onAllNodesWithText("ABC 1234")[0].assertExists()
        compose.onNodeWithText("Hold 2 seconds for SOS").assertExists()
        compose.onNodeWithText("Share trip").assertExists()
    }

    @Test
    fun ride_on_trip_offline_at_1_3x() = check("ride_on_trip_offline") {
        RideScreen(
            RideUiState(rideId = 7, ride = sampleRide(status = RideStatus.OnTrip, driver = sampleDriver), status = RideStatus.OnTrip, driver = sampleDriver, isOnline = false, gpsEnabled = false),
            {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, map = map,
        )
    }

    @Test
    fun sos_screen_queued_at_1_3x() {
        check("sos_queued") { SosScreen(SosDelivery.Sending(7, 1, waitingForNetwork = true), hotline = "0917 000 0000", emergencyNumber = "911") {} }
        compose.onNodeWithText("Call LGU hotline (0917 000 0000)").assertExists()
        compose.onNodeWithText("Call 911").assertExists()
    }

    @Test
    fun sos_screen_sent_at_1_3x() {
        check("sos_sent") { SosScreen(SosDelivery.Sent(7, SosResponse(1, "Help is on the way.", "0917 000 0000", "911")), hotline = null, emergencyNumber = "911") {} }
        compose.onNodeWithText("Sent").assertExists()
    }

    @Test
    fun about_has_privacy_and_terms_at_1_3x() {
        check("about") { AboutScreen(AboutUiState(privacyUrl = "https://mabigo.example/privacy", termsUrl = "https://mabigo.example/terms", showDevTools = false), {}, {}, {}) }
        compose.onNodeWithText("Privacy policy").assertExists()
        compose.onNodeWithText("Terms of use").assertExists()
    }

    @Test
    fun share_is_not_offered_after_the_ride_ends() {
        compose.setContent {
            MabiGoTheme {
                RideScreen(RideUiState(rideId = 7, ride = sampleRide(status = RideStatus.Completed, driver = sampleDriver), status = RideStatus.Completed, driver = sampleDriver), {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, map = map)
            }
        }
        compose.onAllNodesWithText("Share trip").assertCountEquals(0)
        compose.onAllNodesWithText("Hold 2 seconds for SOS").assertCountEquals(0)
    }

    @Test
    fun sos_needs_a_2_second_hold_a_tap_only_shows_a_hint() {
        var sent = 0
        compose.setContent { MabiGoTheme { SosHoldButton(onActivated = { sent++ }) } }
        compose.onNodeWithContentDescription("SOS emergency button", substring = true).performClick()
        compose.waitForIdle()
        assertEquals(0, sent)
        compose.onNodeWithText("Keep holding the button for 2 seconds to send SOS.").assertExists()

        compose.mainClock.autoAdvance = false
        compose.onNodeWithContentDescription("SOS emergency button", substring = true).performTouchInput { down(center) }
        compose.mainClock.advanceTimeBy(1_500)
        assertEquals("not yet at 1.5 s", 0, sent)
        compose.mainClock.advanceTimeBy(700)
        assertEquals("sent after 2 s", 1, sent)
        compose.onNodeWithContentDescription("SOS emergency button", substring = true).performTouchInput { up() }
        compose.mainClock.autoAdvance = true

        // A normal long-press (about 0.5 s) is not enough...
        compose.onNodeWithContentDescription("SOS emergency button", substring = true).performTouchInput { longClick() }
        compose.waitForIdle()
        assertEquals(1, sent)
        // ...but TalkBack's double-tap-and-hold (the accessibility long-click action) sends.
        compose.onNodeWithContentDescription("SOS emergency button", substring = true).performSemanticsAction(SemanticsActions.OnLongClick)
        compose.waitForIdle()
        assertTrue(sent >= 2)
    }
}
