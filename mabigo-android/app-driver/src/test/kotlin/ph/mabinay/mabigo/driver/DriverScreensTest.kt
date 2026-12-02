package ph.mabinay.mabigo.driver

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
import ph.mabinay.mabigo.core.model.DriverStatus
import ph.mabinay.mabigo.core.model.RideStatus
import ph.mabinay.mabigo.core.network.model.PassengerDto
import ph.mabinay.mabigo.core.network.model.RidePointDto
import ph.mabinay.mabigo.driver.data.DocumentDto
import ph.mabinay.mabigo.driver.data.LicenseDto
import ph.mabinay.mabigo.driver.data.ProfileDto
import ph.mabinay.mabigo.driver.data.StatsDto
import ph.mabinay.mabigo.driver.data.VehicleDto
import ph.mabinay.mabigo.driver.domain.LicenseBanner
import ph.mabinay.mabigo.driver.domain.WizardStep
import ph.mabinay.mabigo.driver.ui.home.HomeScreen
import ph.mabinay.mabigo.driver.ui.home.HomeUiState
import ph.mabinay.mabigo.driver.ui.login.LoginScreen
import ph.mabinay.mabigo.driver.ui.login.LoginUiState
import ph.mabinay.mabigo.driver.ui.offer.OfferScreen
import ph.mabinay.mabigo.driver.ui.offer.OfferUiState
import ph.mabinay.mabigo.driver.ui.photo.PhotoCaptureScreen
import ph.mabinay.mabigo.driver.ui.photo.PhotoUiState
import ph.mabinay.mabigo.driver.ui.profile.ProfileScreen
import ph.mabinay.mabigo.driver.ui.profile.ProfileUiState
import ph.mabinay.mabigo.driver.ui.register.WizardForm
import ph.mabinay.mabigo.driver.ui.register.WizardScreen
import ph.mabinay.mabigo.driver.ui.register.WizardUiState
import ph.mabinay.mabigo.driver.ui.status.StatusScreen
import ph.mabinay.mabigo.driver.ui.status.StatusUiState
import ph.mabinay.mabigo.driver.ui.trip.TripScreen
import ph.mabinay.mabigo.driver.ui.trip.TripUiState
import java.time.OffsetDateTime

/** Renders the driver screens to build/outputs/roborazzi (map replaced by a placeholder). */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w360dp-h780dp-xhdpi")
class DriverScreensTest {
    @get:Rule val compose = createComposeRule()

    private fun shot(name: String) = compose.onRoot().captureRoboImage("build/outputs/roborazzi/driver_$name.png")

    private val docs = listOf("license_front", "license_back", "selfie_with_license", "vehicle_photo", "profile_photo", "or_cr")
    private val approved = driver(DriverStatus.Approved).copy(
        phone = "+639171234567", statusLabel = "Approved",
        profile = ProfileDto("Pedro Santos", "1990-05-01", 1, "Poblacion", "Purok 3", "Maria Santos", "+639181234567", true, true),
        vehicle = VehicleDto(ph.mabinay.mabigo.core.model.VehicleType.HabalHabal, "ABC 1234", null, "Honda TMX", "Red"),
        license = LicenseDto("N01-23-456789", "2026-12-20", "A, A1", 22),
        requiredDocuments = docs, documents = docs.map { DocumentDto(it, status = "accepted") },
    )

    @Test
    fun login_code() {
        compose.setContent { MabiGoTheme { LoginScreen(LoginUiState(phone = "0917 123 4567", codeSent = true, code = "12"), {}, {}, {}, {}, {}) } }
        shot("login_code")
    }

    @Test
    fun wizard_personal() {
        compose.setContent {
            MabiGoTheme {
                WizardScreen(WizardUiState(loading = false, form = WizardForm(fullName = "Pedro Santos", birthdate = "2010-01-01", barangayName = "Poblacion"),
                    errors = mapOf("birthdate" to ph.mabinay.mabigo.core.ui.UiText.Res(R.string.wizard_err_age))), {}, {}, {}, {}, {})
            }
        }
        compose.onNodeWithText("You must be at least 18 years old to drive for MabiGo.").assertExists()
        shot("wizard_personal")
    }

    @Test
    fun wizard_photos() {
        val self = driver(DriverStatus.Draft).copy(requiredDocuments = docs,
            documents = listOf(DocumentDto("license_front", status = "pending"), DocumentDto("license_back", status = "rejected", rejectReason = "Blurry, please retake")),
            missingDocuments = listOf("selfie_with_license", "vehicle_photo", "profile_photo", "or_cr"))
        compose.setContent { MabiGoTheme { WizardScreen(WizardUiState(loading = false, step = WizardStep.Photos, self = self, highlightDocuments = setOf("license_back")), {}, {}, {}, {}, {}) } }
        shot("wizard_photos")
    }

    @Test
    fun photo_capture_uploading() {
        compose.setContent { MabiGoTheme { PhotoCaptureScreen(PhotoUiState("license_front", uploading = true, progress = 0.45f, photo = android.net.Uri.EMPTY), null, {}, {}, {}, {}, {}) } }
        compose.onNodeWithText("Uploading… 45%").assertExists()
        shot("photo_capture")
    }

    @Test
    fun waiting_resubmit_with_reason() {
        val self = driver(DriverStatus.Resubmit).copy(statusReason = "Please re-upload: License back (blurry)", submittedAt = "2026-11-28T08:00:00+08:00",
            documents = listOf(DocumentDto("license_back", status = "rejected", rejectReason = "Blurry")))
        compose.setContent { MabiGoTheme { StatusScreen(StatusUiState(self = self, refreshing = false), false, {}, {}, {}, {}, {}) } }
        compose.onNodeWithText("Please re-upload: License (back)").assertExists()
        shot("waiting_resubmit")
    }

    @Test
    fun suspended_license_expired() {
        val self = driver(DriverStatus.Suspended, canGoOnline = false, expired = true).copy(statusReason = "License expired on 2026-11-28.")
        compose.setContent { MabiGoTheme { StatusScreen(StatusUiState(self = self, refreshing = false), true, {}, {}, {}, {}, {}) } }
        compose.onNodeWithText("Your driver's license has expired").assertExists()
        shot("suspended")
    }

    @Test
    fun home_online() {
        compose.setContent {
            MabiGoTheme {
                HomeScreen(HomeUiState(self = approved, online = true, stats = StatsDto(4, 180.0, ratingAvg = 4.8, ratingCount = 21), licenseBanner = LicenseBanner.Warning30, licenseDaysLeft = 22, showBackgroundLocationCard = true),
                    {}, {}, {}, {}, {}, {})
            }
        }
        compose.onNodeWithText("Go Offline").assertExists()
        compose.onNodeWithText("You're online").assertExists()
        compose.onNodeWithText("Powered by EAJ Web Development Services").assertExists()
        shot("home_online")
    }

    @Test
    fun home_offline() {
        compose.setContent { MabiGoTheme { HomeScreen(HomeUiState(self = approved, online = false, stats = StatsDto()), {}, {}, {}, {}, {}, {}) } }
        compose.onNodeWithText("Go Online").assertExists()
        shot("home_offline")
    }

    @Test
    fun offer_card() {
        compose.setContent {
            MabiGoTheme {
                OfferScreen(OfferUiState(loading = false, secondsLeft = 14, offer = offer().copy(pickup = RidePointDto(9.73, 122.92, address = "Poblacion, Mabinay", details = "Near the chapel"),
                    dropoff = RidePointDto(9.74, 122.93, label = "Mabinay Public Market"), passengerCount = 2, note = "May dala akong bigas", distanceToPickupKm = 1.2, fareEstimate = 45.0)), {}, {}, {})
            }
        }
        shot("offer")
    }

    @Test
    fun offer_already_taken() {
        compose.setContent { MabiGoTheme { OfferScreen(OfferUiState(loading = false, offer = offer(), closedMessage = ph.mabinay.mabigo.core.ui.UiText.Res(R.string.offer_taken)), {}, {}, {}) } }
        compose.onNodeWithText("Already taken by another driver").assertExists()
        shot("offer_taken")
    }

    @Test
    fun trip_arrived_no_show_countdown() {
        val now = OffsetDateTime.parse("2026-11-28T10:02:30+08:00").toInstant().toEpochMilli()
        val r = ride(RideStatus.Arrived, "2026-11-28T10:00:00+08:00", "2026-11-28T10:05:00+08:00").copy(
            pickup = RidePointDto(9.73, 122.92, address = "Poblacion", details = "Chapel"), dropoff = RidePointDto(9.74, 122.93, label = "Market"),
            passenger = PassengerDto("Juan Dela Cruz", "+639171234567"), statusLabel = "Driver arrived")
        compose.setContent { MabiGoTheme { TripScreen(TripUiState(ride = r, now = now), {}, {}, {}, {}, {}, {}, map = { Box(it.background(MabiColors.Line)) }) } }
        compose.onNodeWithText("No-show available in 2:30").assertExists()
        shot("trip_arrived")
    }

    @Test
    fun profile() {
        compose.setContent { MabiGoTheme { ProfileScreen(ProfileUiState(self = approved), {}, {}, {}, {}) } }
        shot("profile")
    }
}
