package ph.mabinay.mabigo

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
import ph.mabinay.mabigo.core.designsystem.theme.MabiGoTheme
import ph.mabinay.mabigo.core.network.SosDelivery
import ph.mabinay.mabigo.core.ui.SosScreen
import ph.mabinay.mabigo.ui.welcome.WelcomeScreen
import ph.mabinay.mabigo.ui.welcome.WelcomeUiState

/** values-ceb (draft Binisaya, prompt 10) is picked up on a phone set to Cebuano. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "ceb-w360dp-h780dp-xhdpi")
class CebuanoStringsTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun welcome_in_binisaya() {
        compose.setContent { MabiGoTheme { WelcomeScreen(WelcomeUiState(), null, {}, {}, {}, {}, {}, {}, {}) } }
        compose.onNodeWithText("Padayon").assertExists()
        compose.onNodeWithText("Imong ngalan").assertExists()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/passenger_welcome_ceb.png")
    }

    @Test
    fun sos_screen_in_binisaya() {
        compose.setContent { MabiGoTheme { SosScreen(SosDelivery.Sending(7, 1, waitingForNetwork = false), hotline = "0917 000 0000", emergencyNumber = "911") {} } }
        compose.onNodeWithText("Tawagi ang LGU hotline (0917 000 0000)").assertExists()
        compose.onNodeWithText("Gipadala…").assertExists()
    }
}
