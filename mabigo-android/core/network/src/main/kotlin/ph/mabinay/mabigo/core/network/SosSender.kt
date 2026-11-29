package ph.mabinay.mabigo.core.network

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import ph.mabinay.mabigo.core.model.GeoPoint
import ph.mabinay.mabigo.core.network.error.ApiError
import ph.mabinay.mabigo.core.network.model.SosResponse
import javax.inject.Inject
import javax.inject.Singleton

/** Where an SOS is (prompt 10): shown on the SOS screen of both apps. */
sealed interface SosDelivery {
    data object Idle : SosDelivery

    /** Being sent. [waitingForNetwork]: no signal, it is queued and goes out as soon as possible. */
    data class Sending(val rideId: Long, val attempt: Int, val waitingForNetwork: Boolean) : SosDelivery

    data class Sent(val rideId: Long, val response: SosResponse) : SosDelivery

    /** Refused by the API (e.g. the ride already ended) or no location at all. Not retried. */
    data class Failed(val rideId: Long, val error: ApiError?, val noLocation: Boolean = false) : SosDelivery
}

/** True when this state belongs to [rideId]. */
fun SosDelivery.forRide(rideId: Long): Boolean = when (this) {
    is SosDelivery.Sending -> this.rideId == rideId
    is SosDelivery.Sent -> this.rideId == rideId
    is SosDelivery.Failed -> this.rideId == rideId
    SosDelivery.Idle -> false
}

/**
 * Sends `POST /rides/{id}/sos` and keeps retrying while there is no signal (prompt 10: "if
 * offline, queue it and retry"). Lives as a singleton in an app-wide scope, so leaving the ride
 * screen does not cancel it; it does not survive the app process being killed.
 */
@Singleton
class SosSender(
    private val network: NetworkMonitor,
    private val scope: CoroutineScope,
    private val retryDelaysMs: List<Long>,
) {
    @Inject
    constructor(network: NetworkMonitor) : this(network, CoroutineScope(SupervisorJob() + Dispatchers.IO), DEFAULT_RETRY_DELAYS_MS)

    private val _state = MutableStateFlow<SosDelivery>(SosDelivery.Idle)
    val state: StateFlow<SosDelivery> = _state.asStateFlow()
    private var job: Job? = null

    /**
     * Starts sending (ignored while the same ride's SOS is already being sent).
     * [location]: current fix, else the last known one, else a fallback such as the pickup point.
     */
    fun send(rideId: Long, location: suspend () -> GeoPoint?, call: suspend (GeoPoint) -> ApiResult<SosResponse>) {
        val current = _state.value
        if (current is SosDelivery.Sending && current.rideId == rideId && job?.isActive == true) return
        _state.value = SosDelivery.Sending(rideId, 1, waitingForNetwork = false)
        job?.cancel()
        job = scope.launch {
            val at = runCatching { location() }.getOrNull()
            if (at == null) {
                _state.value = SosDelivery.Failed(rideId, null, noLocation = true)
                return@launch
            }
            var attempt = 0
            while (true) {
                attempt++
                if (!network.isOnline.first()) {
                    _state.value = SosDelivery.Sending(rideId, attempt, waitingForNetwork = true)
                    network.isOnline.first { it }
                }
                _state.value = SosDelivery.Sending(rideId, attempt, waitingForNetwork = false)
                when (val r = call(at)) {
                    is ApiResult.Success -> {
                        _state.value = SosDelivery.Sent(rideId, r.data)
                        return@launch
                    }
                    is ApiResult.Failure -> {
                        if (!isRetryable(r.error)) {
                            _state.value = SosDelivery.Failed(rideId, r.error)
                            return@launch
                        }
                        _state.value = SosDelivery.Sending(rideId, attempt, waitingForNetwork = r.error is ApiError.Network || r.error is ApiError.Timeout)
                        delay(retryDelaysMs[minOf(attempt - 1, retryDelaysMs.lastIndex)])
                    }
                }
            }
        }
    }

    /** Closes the SOS screen state (a running send keeps going in the background). */
    fun dismiss() {
        if (_state.value !is SosDelivery.Sending) _state.value = SosDelivery.Idle
    }

    companion object {
        val DEFAULT_RETRY_DELAYS_MS = listOf(2_000L, 4_000L, 8_000L, 15_000L, 30_000L)

        /** No signal, timeouts, 5xx and 429 are retried; other 4xx answers are final. */
        fun isRetryable(e: ApiError): Boolean = when (e) {
            ApiError.Network, ApiError.Timeout, is ApiError.ServerError, is ApiError.TooManyRequests -> true
            is ApiError.Unknown -> e.httpStatus == null || e.httpStatus >= 500
            else -> false
        }
    }
}
