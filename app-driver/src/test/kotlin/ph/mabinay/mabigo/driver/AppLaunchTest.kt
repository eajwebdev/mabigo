package ph.mabinay.mabigo.driver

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

/** Driver app launch on Robolectric (API 35): splash with EAJ credit -> home with footer. */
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
        compose.onNodeWithText("Driver").assertExists()
        compose.onNodeWithText("Developed by", substring = true).assertExists()
        if (api >= 26) compose.onRoot().captureRoboImage("build/outputs/roborazzi/driver_splash_api$api.png")

        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(1_500))
        compose.waitForIdle()

        compose.onNodeWithText("Maayong adlaw, driver!").assertExists()
        compose.onNodeWithText("DRIVER").assertExists()
        val footer = compose.onNodeWithText("Powered by EAJ Web Development Services")
        footer.assertExists()
        if (api >= 26) compose.onRoot().captureRoboImage("build/outputs/roborazzi/driver_home_api$api.png")

        footer.performClick()
        val intent = shadowOf(ApplicationProvider.getApplicationContext<Application>()).nextStartedActivity
        assertEquals(Intent.ACTION_VIEW, intent.action)
        assertEquals("https://www.facebook.com/eajwebdev", intent.dataString)
    }
}
