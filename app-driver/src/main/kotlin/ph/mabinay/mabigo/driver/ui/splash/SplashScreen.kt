package ph.mabinay.mabigo.driver.ui.splash

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.res.stringResource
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
import ph.mabinay.mabigo.core.designsystem.brand.BrandedSplash
import ph.mabinay.mabigo.core.designsystem.theme.MabiGoTheme
import ph.mabinay.mabigo.core.network.ApiResult
import ph.mabinay.mabigo.core.network.error.ApiError
import ph.mabinay.mabigo.driver.R
import ph.mabinay.mabigo.driver.data.DriverAccount
import ph.mabinay.mabigo.driver.domain.ApprovalGate
import ph.mabinay.mabigo.driver.domain.GateDestination
import javax.inject.Inject

data class SplashUiState(val destination: GateDestination? = null)

/** Branded splash (>= 1.2 s) while the approval gate decides where the driver may go. */
@HiltViewModel
class SplashViewModel @Inject constructor(private val account: DriverAccount) : ViewModel() {
    private val _uiState = MutableStateFlow(SplashUiState())
    val uiState: StateFlow<SplashUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            val minimum = async { delay(DURATION_MS) }
            val dest = decide()
            minimum.await()
            _uiState.value = SplashUiState(dest)
        }
    }

    private suspend fun decide(): GateDestination {
        if (!account.isLoggedIn()) return GateDestination.Login
        return when (val r = withTimeoutOrNull(5_000) { account.refresh() }) {
            is ApiResult.Success -> ApprovalGate.destination(true, r.data)
            is ApiResult.Failure -> if (r.error is ApiError.Unauthenticated) GateDestination.Login else GateDestination.Waiting
            null -> GateDestination.Waiting // offline: the status screen offers retry; Home stays gated
        }
    }

    companion object {
        const val DURATION_MS = 1_200L
    }
}

@Composable
fun SplashRoute(onDestination: (GateDestination) -> Unit, viewModel: SplashViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(state.destination) { state.destination?.let(onDestination) }
    BrandedSplash(subtitle = stringResource(R.string.splash_subtitle))
}

@Preview(widthDp = 360, heightDp = 720)
@Composable
private fun SplashPreview() {
    MabiGoTheme { BrandedSplash(subtitle = "Driver") }
}
