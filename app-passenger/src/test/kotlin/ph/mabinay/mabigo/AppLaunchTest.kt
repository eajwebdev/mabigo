package ph.mabinay.mabigo

import android.app.Application
import android.content.Intent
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
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Duration

/**
 * Launches the real MainActivity (Hilt, splash, navigation) on Robolectric
 * (API 35; Robolectric 4.18 has no API 23 runtime): branded splash with the EAJ credit -> home with the PoweredByEAJ footer.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w360dp-h740dp-xhdpi")
class AppLaunchTest {

    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun splash_then_home_with_eaj_footer() {
        val api = Build.VERSION.SDK_INT
        compose.onNodeWithContentDescription("MabiGo").assertExists()
        compose.onNodeWithText("Developed by", substring = true).assertExists()
        compose.onNodeWithText("EAJ Web Development Services", substring = true).assertExists()
        if (api >= 26) compose.onRoot().captureRoboImage("build/outputs/roborazzi/passenger_splash_api$api.png")

        // Branded splash lasts 1.2 s.
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(1_500))
        compose.waitForIdle()

        compose.onNodeWithText("Sakay na, Mabinayanon!").assertExists()
        compose.onNodeWithText("Map preview").assertExists()
        compose.onNodeWithText("Realtime test").assertExists()
        val footer = compose.onNodeWithText("Powered by EAJ Web Development Services")
        footer.assertExists()
        if (api >= 26) compose.onRoot().captureRoboImage("build/outputs/roborazzi/passenger_home_api$api.png")

        footer.performClick()
        val intent = shadowOf(ApplicationProvider.getApplicationContext<Application>()).nextStartedActivity
        assertEquals(Intent.ACTION_VIEW, intent.action)
        assertEquals("https://www.facebook.com/eajwebdev", intent.dataString)
    }
}
