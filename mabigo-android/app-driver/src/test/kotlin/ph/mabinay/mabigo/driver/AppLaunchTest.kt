package ph.mabinay.mabigo.driver

import android.Manifest
import android.app.Application
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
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
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ph.mabinay.mabigo.driver.tracking.DriverLocationService
import java.time.Duration

/** Driver app launch on Robolectric (API 35): splash with EAJ credit -> login (not signed in) with footer. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w360dp-h740dp-xhdpi")
class AppLaunchTest {

    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun splash_then_login_with_eaj_footer() {
        val api = Build.VERSION.SDK_INT
        compose.onNodeWithContentDescription("MabiGo").assertExists()
        compose.onNodeWithText("Driver").assertExists()
        compose.onNodeWithText("Developed by", substring = true).assertExists()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/driver_splash_api$api.png")

        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(1_500))
        compose.waitForIdle()

        compose.onNodeWithText("Maayong adlaw, driver!").assertExists()
        compose.onNodeWithText("Send code").assertExists()
        val footer = compose.onNodeWithText("Powered by EAJ Web Development Services")
        footer.assertExists()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/driver_login_api$api.png")

        footer.performClick()
        val intent = shadowOf(ApplicationProvider.getApplicationContext<Application>()).nextStartedActivity
        assertEquals(Intent.ACTION_VIEW, intent.action)
        assertEquals("https://www.facebook.com/eajwebdev", intent.dataString)
    }
}

/** Prompt 08 tracking: foreground service of type location with the permanent notification. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class DriverLocationServiceTest {
    @Test
    fun starts_foreground_with_type_location_and_go_offline_action() {
        val controller = Robolectric.buildService(DriverLocationService::class.java).create()
        val service = controller.get()
        controller.startCommand(0, 1)

        val shadow = shadowOf(service)
        assertEquals(DriverLocationService.NOTIFICATION_ID, shadow.lastForegroundNotificationId)
        assertEquals(ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION, service.foregroundServiceType)
        val notification = shadow.lastForegroundNotification
        assertEquals("MabiGo: You're online, location shared with the LGU", shadowOf(notification).contentTitle)
        assertTrue((notification.flags and android.app.Notification.FLAG_ONGOING_EVENT) != 0)
        assertEquals("Go Offline", notification.actions.single().title)

        // The notification's Go Offline action stops tracking completely.
        controller.withIntent(Intent(service, DriverLocationService::class.java).setAction(DriverLocationService.ACTION_GO_OFFLINE)).startCommand(0, 2)
        assertTrue(shadow.isForegroundStopped)
        assertTrue(shadow.isStoppedBySelf)
        controller.destroy()
    }

    @Test
    fun manifest_matches_the_starter_snippet() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        @Suppress("DEPRECATION")
        val requested = app.packageManager.getPackageInfo(app.packageName, PackageManager.GET_PERMISSIONS).requestedPermissions.orEmpty().toSet()
        listOf(
            Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_BACKGROUND_LOCATION, Manifest.permission.FOREGROUND_SERVICE,
            Manifest.permission.FOREGROUND_SERVICE_LOCATION, Manifest.permission.POST_NOTIFICATIONS, Manifest.permission.CAMERA,
            Manifest.permission.RECEIVE_BOOT_COMPLETED, Manifest.permission.VIBRATE,
        ).forEach { assertTrue("$it declared", it in requested) }
    }
}
