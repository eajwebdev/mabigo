package ph.mabinay.mabigo

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ph.mabinay.mabigo.core.designsystem.theme.MabiColors
import ph.mabinay.mabigo.core.designsystem.theme.MabiGoTheme
import ph.mabinay.mabigo.core.location.LocationPermissionStatus
import ph.mabinay.mabigo.core.model.Barangay
import ph.mabinay.mabigo.core.model.DropOff
import ph.mabinay.mabigo.core.model.GeoPoint
import ph.mabinay.mabigo.core.model.Place
import ph.mabinay.mabigo.core.model.RideStatus
import ph.mabinay.mabigo.data.BookingDraft
import ph.mabinay.mabigo.ui.about.AboutScreen
import ph.mabinay.mabigo.ui.about.AboutUiState
import ph.mabinay.mabigo.ui.dropoff.DropOffSearchScreen
import ph.mabinay.mabigo.ui.dropoff.DropOffSearchUiState
import ph.mabinay.mabigo.ui.history.HistoryScreen
import ph.mabinay.mabigo.ui.history.HistoryUiState
import ph.mabinay.mabigo.ui.home.HomeScreen
import ph.mabinay.mabigo.ui.home.HomeUiState
import ph.mabinay.mabigo.ui.profile.ProfileScreen
import ph.mabinay.mabigo.ui.profile.ProfileUiState
import ph.mabinay.mabigo.ui.ride.RideScreen
import ph.mabinay.mabigo.ui.ride.RideUiState
import ph.mabinay.mabigo.ui.welcome.WelcomeScreen
import ph.mabinay.mabigo.ui.welcome.WelcomeUiState
import ph.mabinay.mabigo.core.ui.UiText

/**
 * Renders the passenger screens (stateless, map replaced by a placeholder: Google Maps cannot run
 * on the JVM) to build/outputs/roborazzi for visual review, and checks key texts.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w360dp-h780dp-xhdpi")
class ScreensScreenshotTest {
    @get:Rule val compose = createComposeRule()

    private val mapPlaceholder: @androidx.compose.runtime.Composable (Modifier) -> Unit = { Box(it.background(MabiColors.Line)) }

    private fun shot(name: String) = compose.onRoot().captureRoboImage("build/outputs/roborazzi/passenger_$name.png")

    @Test
    fun welcome() {
        compose.setContent {
            MabiGoTheme {
                WelcomeScreen(WelcomeUiState(name = "Juan Dela Cruz", phone = "0917 123 4567", privacyAccepted = true), null, {}, {}, {}, {}, {}, {}, {})
            }
        }
        compose.onNodeWithText("Continue").assertExists()
        shot("welcome")
    }

    @Test
    fun home_book() {
        compose.setContent {
            MabiGoTheme {
                HomeScreen(
                    state = HomeUiState(
                        permission = LocationPermissionStatus.Precise,
                        pickupLabel = "Poblacion, Mabinay, Negros Oriental",
                        draft = BookingDraft(
                            pickup = GeoPoint.MABINAY_CENTER,
                            pickupDetails = "In front of the chapel",
                            dropOff = DropOff.AtPlace(Place(1, "Mabinay Public Market", 1, null, GeoPoint(9.74, 122.93), "Poblacion")),
                            passengers = 2,
                        ),
                        nearbyDrivers = 4,
                        fareRange = "₱40–₱55",
                        distanceKm = 2.4,
                        guestName = "Juan Dela Cruz",
                        guestPhone = "0917 123 4567",
                    ),
                    onRequestPermission = {}, onTurnOnGps = {}, onRetry = {}, onUseMyLocation = {}, onChooseDropOff = {}, onClearDropOff = {},
                    onCancelChoosingOnMap = {}, onPickupDetailsChange = {}, onVehicleChange = {}, onPassengersChange = {}, onNoteChange = {},
                    onBook = {}, onOpenHistory = {}, onOpenProfile = {}, onOpenAbout = {}, map = mapPlaceholder,
                )
            }
        }
        compose.onNodeWithText("Book MabiGo").assertExists()
        compose.onNodeWithText("Powered by EAJ Web Development Services").assertExists()
        shot("home")
    }

    @Test
    fun home_offline_gps_off_no_permission() {
        compose.setContent {
            MabiGoTheme {
                HomeScreen(
                    state = HomeUiState(permission = LocationPermissionStatus.Denied, isOnline = false, gpsEnabled = false),
                    onRequestPermission = {}, onTurnOnGps = {}, onRetry = {}, onUseMyLocation = {}, onChooseDropOff = {}, onClearDropOff = {},
                    onCancelChoosingOnMap = {}, onPickupDetailsChange = {}, onVehicleChange = {}, onPassengersChange = {}, onNoteChange = {},
                    onBook = {}, onOpenHistory = {}, onOpenProfile = {}, onOpenAbout = {}, map = mapPlaceholder,
                )
            }
        }
        compose.onNodeWithText("No internet connection").assertExists()
        compose.onNodeWithText("Allow location").assertExists()
        shot("home_offline_permission")
    }

    @Test
    fun home_blocked() {
        compose.setContent {
            MabiGoTheme {
                HomeScreen(
                    state = HomeUiState(
                        permission = LocationPermissionStatus.Precise,
                        blockedMessage = UiText.Raw("This phone number is blocked after 3 no-shows. Please contact the LGU of Mabinay: 0917 000 0000."),
                        lguHotline = "0917 000 0000",
                    ),
                    onRequestPermission = {}, onTurnOnGps = {}, onRetry = {}, onUseMyLocation = {}, onChooseDropOff = {}, onClearDropOff = {},
                    onCancelChoosingOnMap = {}, onPickupDetailsChange = {}, onVehicleChange = {}, onPassengersChange = {}, onNoteChange = {},
                    onBook = {}, onOpenHistory = {}, onOpenProfile = {}, onOpenAbout = {}, map = mapPlaceholder,
                )
            }
        }
        compose.onNodeWithText("Booking is blocked").assertExists()
        compose.onNodeWithText("Call the LGU (0917 000 0000)").assertExists()
        shot("home_blocked")
    }

    @Test
    fun dropoff_search() {
        compose.setContent {
            MabiGoTheme {
                DropOffSearchScreen(
                    DropOffSearchUiState(
                        query = "ma",
                        loading = false,
                        results = listOf(
                            DropOff.AtPlace(Place(1, "Mabinay Public Market", 1, null, GeoPoint(9.74, 122.93), "Poblacion")),
                            DropOff.AtPlace(Place(2, "Mabinay Spring Park", 3, null, GeoPoint(9.75, 122.94), "Mayaposi")),
                            DropOff.AtBarangay(Barangay(5, "Manlingay", GeoPoint(9.76, 122.95))),
                        ),
                    ),
                    {}, {}, {}, {}, {},
                )
            }
        }
        shot("dropoff_search")
    }

    private fun ride(state: RideUiState, name: String) {
        compose.setContent {
            MabiGoTheme {
                RideScreen(state, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, map = mapPlaceholder)
            }
        }
        shot(name)
    }

    @Test
    fun ride_searching() {
        ride(RideUiState(rideId = 7, ride = sampleRide(), status = RideStatus.Searching, isLive = true), "ride_searching")
        compose.onNodeWithText("Cancel booking").assertExists()
    }

    @Test
    fun ride_tracking_stale() {
        val now = 1_000_000L
        ride(
            RideUiState(
                rideId = 7, ride = sampleRide(status = RideStatus.Accepted, driver = sampleDriver).copy(etaMinutes = 4),
                status = RideStatus.Accepted, driver = sampleDriver.copy(ratingAvg = 4.8, ratingCount = 52, vehicleMake = "Honda TMX", vehicleColor = "Red"),
                driverPosition = GeoPoint(9.73, 122.92), lastLocationAtMillis = now - 45_000, nowMillis = now, isLive = false,
            ),
            "ride_tracking_stale",
        )
        compose.onNodeWithText("LGU Verified").assertExists()
        compose.onNodeWithText("Last updated 45 s ago").assertExists()
        compose.onNodeWithText("Call driver").assertExists()
    }

    @Test
    fun ride_on_trip() = ride(
        RideUiState(rideId = 7, ride = sampleRide(status = RideStatus.OnTrip, driver = sampleDriver), status = RideStatus.OnTrip, driver = sampleDriver, isLive = true),
        "ride_on_trip",
    )

    @Test
    fun ride_completed_rating() {
        ride(
            RideUiState(rideId = 7, ride = sampleRide(status = RideStatus.Completed, driver = sampleDriver), status = RideStatus.Completed, driver = sampleDriver, ratingScore = 4),
            "ride_completed",
        )
        compose.onNodeWithText("Please pay ₱45 in cash").assertExists()
        compose.onNodeWithText("Salamat sa pagsakay!").assertExists()
    }

    @Test
    fun ride_expired() = ride(RideUiState(rideId = 7, ride = sampleRide(status = RideStatus.Expired), status = RideStatus.Expired), "ride_expired")

    @Test
    fun history() {
        compose.setContent {
            MabiGoTheme {
                HistoryScreen(
                    HistoryUiState(
                        rides = listOf(
                            sampleRide(9, RideStatus.Completed, sampleDriver).copy(createdAt = "2026-11-28T09:15:00+08:00", statusLabel = "Completed"),
                            sampleRide(8, RideStatus.Cancelled).copy(createdAt = "2026-11-27T17:40:00+08:00", statusLabel = "Cancelled"),
                        ),
                        loading = false,
                    ),
                    {}, {}, {}, {},
                )
            }
        }
        shot("history")
    }

    @Test
    fun history_empty() {
        compose.setContent { MabiGoTheme { HistoryScreen(HistoryUiState(loading = false), {}, {}, {}, {}) } }
        compose.onNodeWithText("No trips yet").assertExists()
    }

    @Test
    fun profile() {
        compose.setContent { MabiGoTheme { ProfileScreen(ProfileUiState(name = "Juan Dela Cruz", phone = "0917 123 4567"), {}, {}, {}, {}, {}, {}) } }
        shot("profile")
    }

    @Test
    fun about() {
        compose.setContent { MabiGoTheme { AboutScreen(AboutUiState(privacyUrl = "https://mabigo.example/privacy", termsUrl = "https://mabigo.example/terms", showDevTools = false), {}, {}, {}) } }
        compose.onNodeWithText("Visit us on Facebook").assertExists()
        compose.onNodeWithText("Privacy policy").assertExists()
        shot("about")
    }
}
