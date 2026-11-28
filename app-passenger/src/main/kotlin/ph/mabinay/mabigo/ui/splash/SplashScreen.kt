package ph.mabinay.mabigo.ui.splash

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.tooling.preview.Preview
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import ph.mabinay.mabigo.core.database.repository.LookupRepository
import ph.mabinay.mabigo.core.designsystem.brand.BrandedSplash
import ph.mabinay.mabigo.core.designsystem.theme.MabiGoTheme
import ph.mabinay.mabigo.core.network.ApiResult
import ph.mabinay.mabigo.core.network.error.ApiError
import ph.mabinay.mabigo.data.GuestRepository
import ph.mabinay.mabigo.data.RideRepository
import javax.inject.Inject

sealed interface StartDestination {
    data object Welcome : StartDestination
    data object Home : StartDestination
    data class Ride(val rideId: Long) : StartDestination
}

data class SplashUiState(val destination: StartDestination? = null)

/**
 * Branded splash (>= 1.2 s) while deciding where to go: Welcome on first launch,
 * the active ride if there is one (restore after the app was killed), else Home.
 */
@HiltViewModel
class SplashViewModel @Inject constructor(
    private val guests: GuestRepository,
    private val rides: RideRepository,
    private val lookups: LookupRepository,
) : ViewModel() {
    private val _uiState = MutableStateFlow(SplashUiState())
    val uiState: StateFlow<SplashUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch { lookups.refreshConfig() }
        viewModelScope.launch {
            val minimum = async { delay(DURATION_MS) }
            val destination = decide()
            minimum.await()
            _uiState.value = SplashUiState(destination)
        }
    }

    private suspend fun decide(): StartDestination {
        if (!guests.hasSession()) return StartDestination.Welcome
        var result = withTimeoutOrNull(ACTIVE_RIDE_TIMEOUT_MS) { rides.activeRide() }
        if (result is ApiResult.Failure && result.error is ApiError.Unauthenticated && guests.refreshSession()) {
            result = withTimeoutOrNull(ACTIVE_RIDE_TIMEOUT_MS) { rides.activeRide() }
        }
        val active = (result as? ApiResult.Success)?.data
        return if (active != null) StartDestination.Ride(active.id) else StartDestination.Home
    }

    companion object {
        const val DURATION_MS = 1_200L
        const val ACTIVE_RIDE_TIMEOUT_MS = 5_000L
    }
}

@Composable
fun SplashRoute(onDestination: (StartDestination) -> Unit, viewModel: SplashViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(state.destination) { state.destination?.let(onDestination) }
    BrandedSplash()
}

@Preview(widthDp = 360, heightDp = 720)
@Composable
private fun SplashPreview() {
    MabiGoTheme { BrandedSplash() }
}
