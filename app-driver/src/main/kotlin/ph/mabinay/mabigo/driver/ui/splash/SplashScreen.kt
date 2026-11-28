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
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import ph.mabinay.mabigo.core.designsystem.brand.BrandedSplash
import ph.mabinay.mabigo.driver.R
import ph.mabinay.mabigo.core.designsystem.theme.MabiGoTheme
import javax.inject.Inject

data class SplashUiState(val finished: Boolean = false)

/**
 * Holds the branded splash for [DURATION_MS]. In the passenger phase this is also where the app
 * decides between Login, Registration, Waiting for approval and Home (approved).
 */
@HiltViewModel
class SplashViewModel @Inject constructor() : ViewModel() {
    private val _uiState = MutableStateFlow(SplashUiState())
    val uiState: StateFlow<SplashUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            delay(DURATION_MS)
            _uiState.value = SplashUiState(finished = true)
        }
    }

    companion object {
        const val DURATION_MS = 1_200L
    }
}

@Composable
fun SplashRoute(
    onFinished: () -> Unit,
    viewModel: SplashViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(state.finished) { if (state.finished) onFinished() }
    BrandedSplash(subtitle = stringResource(R.string.splash_subtitle))
}

@Preview(widthDp = 360, heightDp = 720)
@Composable
private fun SplashPreview() {
    MabiGoTheme { BrandedSplash(subtitle = "Driver") }
}
