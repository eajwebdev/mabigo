package ph.mabinay.mabigo.core.realtime.dev

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ph.mabinay.mabigo.core.model.MabiGoEnvironment
import ph.mabinay.mabigo.core.network.ApiResult
import ph.mabinay.mabigo.core.network.HealthRepository
import ph.mabinay.mabigo.core.realtime.RealtimeChannels
import ph.mabinay.mabigo.core.realtime.RealtimeClient
import ph.mabinay.mabigo.core.realtime.RealtimeConnectionState
import ph.mabinay.mabigo.core.realtime.RealtimeEvent
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject

/** API health check result for the diagnostics screen. */
sealed interface HealthCheck {
    data object NotRun : HealthCheck
    data object Running : HealthCheck
    data class Ok(val serverTime: String?) : HealthCheck
    data class Failed(val code: String, val message: String?) : HealthCheck
}

data class RealtimeTestUiState(
    val apiBaseUrl: String,
    val reverbEndpoint: String,
    val appKeyConfigured: Boolean,
    val connection: RealtimeConnectionState = RealtimeConnectionState.Idle,
    val channel: String = RealtimeChannels.SMOKE_TEST,
    val subscribed: Boolean = false,
    val eventsReceived: Int = 0,
    val log: List<String> = emptyList(),
    val health: HealthCheck = HealthCheck.NotRun,
)

/**
 * DEBUG diagnostics: connects to Reverb, subscribes to the public smoke-test channel and
 * logs every event (e.g. `ping` broadcast from `php artisan tinker`). Also pings `/health`.
 */
@HiltViewModel
class RealtimeTestViewModel @Inject constructor(
    private val realtime: RealtimeClient,
    private val healthRepository: HealthRepository,
    env: MabiGoEnvironment,
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        RealtimeTestUiState(
            apiBaseUrl = env.apiBaseUrl,
            reverbEndpoint = env.reverb.endpointLabel,
            appKeyConfigured = env.reverb.isConfigured,
        ),
    )
    val uiState: StateFlow<RealtimeTestUiState> = _uiState.asStateFlow()

    private var subscription: Job? = null
    private val clock = SimpleDateFormat("HH:mm:ss", Locale.US)

    init {
        viewModelScope.launch {
            realtime.connectionState.collect { state ->
                _uiState.update { it.copy(connection = state) }
                log("state: ${state.describe()}")
            }
        }
    }

    fun connect() = realtime.connect()

    fun disconnect() {
        unsubscribe()
        realtime.disconnect()
    }

    fun toggleSubscription() {
        if (subscription != null) unsubscribe() else subscribe()
    }

    private fun subscribe() {
        val channel = _uiState.value.channel
        _uiState.update { it.copy(subscribed = true) }
        log("subscribe $channel")
        subscription = viewModelScope.launch {
            realtime.channel(channel).collect { event ->
                when (event) {
                    is RealtimeEvent.Message -> {
                        _uiState.update { it.copy(eventsReceived = it.eventsReceived + 1) }
                        log("EVENT ${event.name}: ${event.data}")
                    }
                    is RealtimeEvent.Subscribed -> log("subscribed to ${event.channel}")
                    is RealtimeEvent.SubscriptionFailed -> log("subscription failed: ${event.reason}")
                }
            }
        }
    }

    private fun unsubscribe() {
        subscription?.cancel()
        subscription = null
        _uiState.update { it.copy(subscribed = false) }
    }

    fun pingApi() {
        _uiState.update { it.copy(health = HealthCheck.Running) }
        viewModelScope.launch {
            val result = when (val r = healthRepository.check()) {
                is ApiResult.Success -> HealthCheck.Ok(r.data.time)
                is ApiResult.Failure -> HealthCheck.Failed(r.error.code, r.error.message)
            }
            _uiState.update { it.copy(health = result) }
            log("GET /health -> $result")
        }
    }

    private fun log(line: String) {
        val stamped = "${clock.format(Date())}  $line"
        _uiState.update { it.copy(log = (listOf(stamped) + it.log).take(MAX_LOG)) }
    }

    override fun onCleared() {
        realtime.disconnect()
    }

    private companion object {
        const val MAX_LOG = 40
    }
}

internal fun RealtimeConnectionState.describe(): String = when (this) {
    RealtimeConnectionState.Idle -> "idle"
    RealtimeConnectionState.Connecting -> "connecting"
    is RealtimeConnectionState.Connected -> "connected (socket $socketId)"
    is RealtimeConnectionState.Reconnecting -> "reconnecting #$attempt in ${retryInMs} ms${lastError?.let { " ($it)" } ?: ""}"
    is RealtimeConnectionState.Unavailable -> "unavailable: $reason"
}
