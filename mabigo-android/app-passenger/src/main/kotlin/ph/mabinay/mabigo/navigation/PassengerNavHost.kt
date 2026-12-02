package ph.mabinay.mabigo.navigation

import android.content.Intent
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import kotlinx.serialization.Serializable
import ph.mabinay.mabigo.BuildConfig
import ph.mabinay.mabigo.core.map.dev.MapPreviewRoute
import ph.mabinay.mabigo.core.realtime.dev.RealtimeTestRoute
import ph.mabinay.mabigo.ui.about.AboutRoute
import ph.mabinay.mabigo.ui.about.AboutViewModel
import ph.mabinay.mabigo.ui.dropoff.DropOffSearchRoute
import ph.mabinay.mabigo.ui.history.HistoryRoute
import ph.mabinay.mabigo.ui.home.HomeRoute
import ph.mabinay.mabigo.ui.profile.ProfileRoute
import ph.mabinay.mabigo.ui.ride.RideRoute
import ph.mabinay.mabigo.ui.splash.SplashRoute
import ph.mabinay.mabigo.ui.splash.StartDestination
import ph.mabinay.mabigo.ui.welcome.WelcomeRoute

@Serializable data object SplashDestination
@Serializable data object WelcomeDestination
@Serializable data object HomeDestination
@Serializable data object DropOffDestination
@Serializable data class RideDestination(val rideId: Long)
@Serializable data object HistoryDestination
@Serializable data object ProfileDestination
@Serializable data object AboutDestination

/** Debug-only diagnostics (registered only in debug builds). */
@Serializable data object MapPreviewDestination
@Serializable data object RealtimeTestDestination

@Composable
fun PassengerNavHost(openRideId: Long? = null, onRideOpened: () -> Unit = {}) {
    val nav = rememberNavController()
    val context = LocalContext.current
    val openLocationSettings = { context.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }

    // Tapping a ride notification opens that ride.
    LaunchedEffect(openRideId) {
        if (openRideId != null && nav.currentDestination != null) {
            nav.navigate(RideDestination(openRideId)) { launchSingleTop = true }
            onRideOpened()
        }
    }

    NavHost(navController = nav, startDestination = SplashDestination) {
        composable<SplashDestination> {
            SplashRoute(onDestination = { dest ->
                val target: Any = when (dest) {
                    StartDestination.Welcome -> WelcomeDestination
                    StartDestination.Home -> HomeDestination
                    is StartDestination.Ride -> RideDestination(dest.rideId)
                }
                nav.navigate(target) { popUpTo(SplashDestination) { inclusive = true } }
            })
        }
        composable<WelcomeDestination> {
            val about: AboutViewModel = hiltViewModel()
            val config by about.uiState.collectAsStateWithLifecycle()
            WelcomeRoute(
                onDone = { nav.navigate(HomeDestination) { popUpTo(WelcomeDestination) { inclusive = true } } },
                privacyUrl = config.privacyUrl,
                lguHotline = config.lguHotline,
                googleClientId = config.googleClientId,
            )
        }
        composable<HomeDestination> {
            HomeRoute(
                onOpenRide = { nav.navigate(RideDestination(it)) },
                onChooseDropOff = { nav.navigate(DropOffDestination) },
                onOpenHistory = { nav.navigate(HistoryDestination) },
                onOpenProfile = { nav.navigate(ProfileDestination) },
                onOpenAbout = { nav.navigate(AboutDestination) },
            )
        }
        composable<DropOffDestination> { DropOffSearchRoute(onDone = { nav.popBackStack() }) }
        composable<RideDestination> {
            RideRoute(
                onBookAgain = { nav.goHome() },
                onBack = { nav.goHome() },
                onTurnOnGps = openLocationSettings,
            )
        }
        composable<HistoryDestination> { HistoryRoute(onBack = { nav.popBackStack() }, onOpenRide = { nav.navigate(RideDestination(it)) }) }
        composable<ProfileDestination> {
            ProfileRoute(
                onBack = { nav.popBackStack() },
                onCleared = { nav.navigate(WelcomeDestination) { popUpTo(0) { inclusive = true } } },
            )
        }
        composable<AboutDestination> {
            AboutRoute(
                onBack = { nav.popBackStack() },
                onOpenMapPreview = { nav.navigate(MapPreviewDestination) },
                onOpenRealtimeTest = { nav.navigate(RealtimeTestDestination) },
            )
        }
        if (BuildConfig.DEBUG) {
            composable<MapPreviewDestination> { MapPreviewRoute(onBack = { nav.popBackStack() }) }
            composable<RealtimeTestDestination> { RealtimeTestRoute(onBack = { nav.popBackStack() }) }
        }
    }
}

/** Back to Home, dropping the ride screen (and anything above Home). */
private fun NavHostController.goHome() {
    if (!popBackStack(HomeDestination, inclusive = false)) {
        navigate(HomeDestination) { popUpTo(0) { inclusive = true } }
    }
}
