package ph.mabinay.mabigo.driver.ui.home

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ph.mabinay.mabigo.driver.BuildConfig
import ph.mabinay.mabigo.core.model.MabiGoEnvironment
import ph.mabinay.mabigo.core.network.ApiResult
import ph.mabinay.mabigo.core.network.HealthRepository
import ph.mabinay.mabigo.core.network.NetworkMonitor
import ph.mabinay.mabigo.driver.push.PushSupport
import javax.inject.Inject

sealed interface ApiStatus {
    data object Checking : ApiStatus
    data object Ok : ApiStatus
    data class Error(val code: String) : ApiStatus
}

data class HomeUiState(
    val versionName: String,
    val apiBaseUrl: String,
    val isOnline: Boolean = true,
    val apiStatus: ApiStatus = ApiStatus.Checking,
    val pushConfigured: Boolean = false,
    val showDevTools: Boolean = BuildConfig.DEBUG,
)

/** Foundation-phase home: connectivity + API health + entry points to the debug tools. */
@HiltViewModel
class HomeViewModel @Inject constructor(
    @ApplicationContext context: Context,
    env: MabiGoEnvironment,
    private val networkMonitor: NetworkMonitor,
    private val healthRepository: HealthRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        HomeUiState(
            versionName = env.versionName,
            apiBaseUrl = env.apiBaseUrl,
            pushConfigured = PushSupport.isConfigured(context),
        ),
    )
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            networkMonitor.isOnline.collect { online -> _uiState.update { it.copy(isOnline = online) } }
        }
        viewModelScope.launch {
            // Re-check the API when the connection comes back.
            networkMonitor.isOnline.drop(1).collect { online -> if (online) checkApi() }
        }
        checkApi()
    }

    fun checkApi() {
        _uiState.update { it.copy(apiStatus = ApiStatus.Checking) }
        viewModelScope.launch {
            val status = when (val r = healthRepository.check()) {
                is ApiResult.Success -> if (r.data.status == "ok") ApiStatus.Ok else ApiStatus.Error(r.data.status)
                is ApiResult.Failure -> ApiStatus.Error(r.error.code)
            }
            _uiState.update { it.copy(apiStatus = status) }
        }
    }
}
