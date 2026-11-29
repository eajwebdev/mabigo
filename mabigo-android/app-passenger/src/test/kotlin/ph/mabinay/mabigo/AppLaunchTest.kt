package ph.mabinay.mabigo

import android.Manifest
import android.app.Application
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Looper
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Duration

/**
 * Launches the real MainActivity (Hilt, splash, navigation) on Robolectric API 35
 * (Robolectric 4.18 has no API 23 runtime): branded splash -> Welcome (first launch) with the EAJ footer.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w360dp-h740dp-xhdpi")
class AppLaunchTest {

    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun first_launch_splash_then_welcome_with_eaj_footer() {
        val api = Build.VERSION.SDK_INT
        compose.onNodeWithContentDescription("MabiGo").assertExists()
        compose.onNodeWithText("Developed by", substring = true).assertExists()
        compose.onNodeWithText("EAJ Web Development Services", substring = true).assertExists()

        // Branded splash lasts 1.2 s, then first launch -> Welcome.
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(1_500))
        compose.waitForIdle()

        compose.onNodeWithText("Sakay na, Mabinayanon!").assertExists()
        compose.onNodeWithText("Mobile number").assertExists()
        val footer = compose.onNodeWithText("Powered by EAJ Web Development Services")
        footer.assertExists()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/passenger_launch_welcome_api$api.png")

        footer.performClick()
        val intent = shadowOf(ApplicationProvider.getApplicationContext<Application>()).nextStartedActivity
        assertEquals(Intent.ACTION_VIEW, intent.action)
        assertEquals("https://www.facebook.com/eajwebdev", intent.dataString)
    }
}

/** Brief / prompt 07: the passenger app must never ask for background location. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class PassengerManifestTest {
    @Test
    fun does_not_declare_background_location() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        @Suppress("DEPRECATION")
        val requested = app.packageManager.getPackageInfo(app.packageName, PackageManager.GET_PERMISSIONS).requestedPermissions.orEmpty().toList()
        assertTrue("foreground location expected", Manifest.permission.ACCESS_FINE_LOCATION in requested)
        assertFalse("ACCESS_BACKGROUND_LOCATION must not be declared", Manifest.permission.ACCESS_BACKGROUND_LOCATION in requested)
        assertFalse(Manifest.permission.FOREGROUND_SERVICE_LOCATION in requested)
    }
}
