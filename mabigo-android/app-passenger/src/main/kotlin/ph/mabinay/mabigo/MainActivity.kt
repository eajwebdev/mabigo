package ph.mabinay.mabigo

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.mutableStateOf
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import dagger.hilt.android.AndroidEntryPoint
import ph.mabinay.mabigo.core.designsystem.theme.MabiGoTheme
import ph.mabinay.mabigo.navigation.PassengerNavHost
import ph.mabinay.mabigo.push.RideNotifications

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    /** Ride to open from a tapped notification. */
    private val pendingRideId = mutableStateOf<Long?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        // System splash (navy + MabiGo mark) on every Android version, then the branded Compose splash.
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) readRideId(intent)
        setContent {
            MabiGoTheme {
                PassengerNavHost(openRideId = pendingRideId.value, onRideOpened = { pendingRideId.value = null })
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        readRideId(intent)
    }

    private fun readRideId(intent: Intent?) {
        val id = intent?.getLongExtra(RideNotifications.EXTRA_RIDE_ID, -1L) ?: -1L
        if (id > 0) pendingRideId.value = id
    }
}
