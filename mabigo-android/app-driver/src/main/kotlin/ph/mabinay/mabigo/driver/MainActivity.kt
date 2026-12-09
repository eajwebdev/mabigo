package ph.mabinay.mabigo.driver

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.mutableStateOf
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import dagger.hilt.android.AndroidEntryPoint
import ph.mabinay.mabigo.core.designsystem.theme.MabiGoTheme
import ph.mabinay.mabigo.driver.navigation.DriverNavHost
import ph.mabinay.mabigo.driver.tracking.TrackingNotifications
import ph.mabinay.mabigo.driver.ui.update.AppUpdateGateRoute

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    private val openOffer = mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) read(intent)
        setContent {
            MabiGoTheme {
                // Blocks every screen while this version is too old (Admin > App Updates).
                AppUpdateGateRoute {
                    DriverNavHost(openOffer = openOffer.value, onOfferOpened = { openOffer.value = false })
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        read(intent)
    }

    private fun read(intent: Intent?) {
        if (intent?.getBooleanExtra(TrackingNotifications.EXTRA_OPEN_OFFER, false) == true) openOffer.value = true
    }
}
