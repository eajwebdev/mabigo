package ph.mabinay.mabigo.driver.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.serialization.Serializable
import ph.mabinay.mabigo.core.map.dev.MapPreviewRoute
import ph.mabinay.mabigo.core.realtime.dev.RealtimeTestRoute
import ph.mabinay.mabigo.driver.BuildConfig
import ph.mabinay.mabigo.driver.domain.GateDestination
import ph.mabinay.mabigo.driver.domain.WizardStep
import ph.mabinay.mabigo.driver.tracking.OfferStore
import ph.mabinay.mabigo.driver.ui.home.HomeRoute
import ph.mabinay.mabigo.driver.ui.login.LoginRoute
import ph.mabinay.mabigo.driver.ui.offer.OfferRoute
import ph.mabinay.mabigo.driver.ui.photo.PhotoCaptureRoute
import ph.mabinay.mabigo.driver.ui.profile.AboutScreen
import ph.mabinay.mabigo.driver.ui.profile.BatteryGuideRoute
import ph.mabinay.mabigo.driver.ui.profile.ProfileRoute
import ph.mabinay.mabigo.driver.ui.register.WizardRoute
import ph.mabinay.mabigo.driver.ui.splash.SplashRoute
import ph.mabinay.mabigo.driver.ui.status.StatusRoute
import ph.mabinay.mabigo.driver.ui.trip.TripRoute
import javax.inject.Inject

@Serializable data object SplashDestination
@Serializable data object LoginDestination
@Serializable data class WizardDestination(val step: String? = null)
@Serializable data class PhotoDestination(val type: String)
@Serializable data object WaitingDestination
@Serializable data object SuspendedDestination
@Serializable data object HomeDestination
@Serializable data object OfferDestination
@Serializable data class TripDestination(val rideId: Long)
@Serializable data object ProfileDestination
@Serializable data object AboutDestination
@Serializable data object BatteryGuideDestination
@Serializable data object MapPreviewDestination
@Serializable data object RealtimeTestDestination

/** Exposes the offer store so any screen can jump to the offer card. */
@HiltViewModel
class NavViewModel @Inject constructor(val offers: OfferStore) : ViewModel()

@Composable
fun DriverNavHost(openOffer: Boolean = false, onOfferOpened: () -> Unit = {}) {
    val nav = rememberNavController()
    val navVm: NavViewModel = hiltViewModel()
    val offer by navVm.offers.current.collectAsStateWithLifecycle()
    val entry by nav.currentBackStackEntryAsState()

    // New offer (Reverb or a tapped notification) -> full-screen offer card, unless on a trip.
    LaunchedEffect(offer?.offer?.rideId, entry?.destination?.route, openOffer) {
        val route = entry?.destination?.route ?: return@LaunchedEffect
        val busy = route.contains("Offer") || route.contains("Trip") || route.contains("Splash")
        if (!busy && (offer != null || openOffer) && route.contains("Home")) {
            nav.navigate(OfferDestination) { launchSingleTop = true }
            onOfferOpened()
        }
    }

    NavHost(navController = nav, startDestination = SplashDestination) {
        composable<SplashDestination> { SplashRoute(onDestination = { nav.gate(it) }) }
        composable<LoginDestination> { LoginRoute(onDone = { nav.gate(it) }) }
        composable<WizardDestination> {
            WizardRoute(onBack = { if (!nav.popBackStack()) nav.gate(GateDestination.Login) }, onOpenPhoto = { nav.navigate(PhotoDestination(it)) }, onDone = { nav.gate(it) })
        }
        composable<PhotoDestination> { PhotoCaptureRoute(onBack = { nav.popBackStack() }) }
        composable<WaitingDestination> { StatusScreenFor(nav, suspended = false) }
        composable<SuspendedDestination> { StatusScreenFor(nav, suspended = true) }
        composable<HomeDestination> {
            HomeRoute(
                onGate = { nav.gate(it) },
                onOpenTrip = { nav.navigate(TripDestination(it)) { launchSingleTop = true } },
                onOpenProfile = { nav.navigate(ProfileDestination) },
                onOpenAbout = { nav.navigate(AboutDestination) },
                onBatteryGuide = { nav.navigate(BatteryGuideDestination) },
            )
        }
        composable<OfferDestination> {
            OfferRoute(
                onAccepted = { id -> nav.navigate(TripDestination(id)) { popUpTo(HomeDestination) } },
                onDone = { nav.popBackStack() },
            )
        }
        composable<TripDestination> { TripRoute(onDone = { nav.popBackStack(HomeDestination, inclusive = false) || nav.navigate(HomeDestination).let { true } }) }
        composable<ProfileDestination> {
            ProfileRoute(
                onBack = { nav.popBackStack() },
                onEdit = { step -> nav.navigate(WizardDestination(step.name)) },
                onLoggedOut = { nav.gate(GateDestination.Login) },
                onAbout = { nav.navigate(AboutDestination) },
            )
        }
        composable<AboutDestination> { AboutScreen(onBack = { nav.popBackStack() }) }
        composable<BatteryGuideDestination> { BatteryGuideRoute(onDone = { nav.popBackStack() }) }
        if (BuildConfig.DEBUG) {
            composable<MapPreviewDestination> { MapPreviewRoute(onBack = { nav.popBackStack() }) }
            composable<RealtimeTestDestination> { RealtimeTestRoute(onBack = { nav.popBackStack() }) }
        }
    }
}

@Composable
private fun StatusScreenFor(nav: NavHostController, suspended: Boolean) {
    StatusRoute(
        suspendedMode = suspended,
        onDestination = { nav.gate(it) },
        onOpenPhoto = { nav.navigate(PhotoDestination(it)) },
        onEdit = { step -> nav.navigate(WizardDestination(step ?: WizardStep.Personal.name)) },
        onLogout = { nav.gate(GateDestination.Login) },
    )
}

/** The approval gate decides the root screen; Home is only reachable when approved. */
private fun NavHostController.gate(dest: GateDestination) {
    val target: Any = when (dest) {
        GateDestination.Login -> LoginDestination
        GateDestination.Registration -> WizardDestination()
        GateDestination.Waiting -> WaitingDestination
        GateDestination.Suspended -> SuspendedDestination
        GateDestination.Home -> HomeDestination
    }
    navigate(target) { popUpTo(0) { inclusive = true } }
}
