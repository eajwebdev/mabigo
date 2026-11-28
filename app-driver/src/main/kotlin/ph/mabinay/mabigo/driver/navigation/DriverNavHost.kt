package ph.mabinay.mabigo.driver.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import kotlinx.serialization.Serializable
import ph.mabinay.mabigo.driver.BuildConfig
import ph.mabinay.mabigo.core.map.dev.MapPreviewRoute
import ph.mabinay.mabigo.core.realtime.dev.RealtimeTestRoute
import ph.mabinay.mabigo.driver.ui.home.HomeRoute
import ph.mabinay.mabigo.driver.ui.splash.SplashRoute

@Serializable data object SplashDestination

@Serializable data object HomeDestination

/** Debug-only diagnostics (registered only in debug builds). */
@Serializable data object MapPreviewDestination

@Serializable data object RealtimeTestDestination

@Composable
fun DriverNavHost() {
    val nav = rememberNavController()
    NavHost(navController = nav, startDestination = SplashDestination) {
        composable<SplashDestination> {
            SplashRoute(onFinished = {
                nav.navigate(HomeDestination) { popUpTo(SplashDestination) { inclusive = true } }
            })
        }
        composable<HomeDestination> {
            HomeRoute(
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
