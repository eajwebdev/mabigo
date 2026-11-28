package ph.mabinay.mabigo.ui.ride

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import ph.mabinay.mabigo.R
import ph.mabinay.mabigo.core.database.repository.LookupRepository
import ph.mabinay.mabigo.core.network.ApiResult
import ph.mabinay.mabigo.core.network.NetworkMonitor
import ph.mabinay.mabigo.core.network.error.ApiErrorCode
import ph.mabinay.mabigo.core.realtime.ride.RideTracker
import ph.mabinay.mabigo.data.BookingDraftStore
import ph.mabinay.mabigo.data.LocationAccess
import ph.mabinay.mabigo.data.RideRepository
import ph.mabinay.mabigo.core.ui.UiText
import ph.mabinay.mabigo.core.ui.toUiText
import javax.inject.Inject

/** Clock seam so tests control "now". */
fun interface Clock {
    fun now(): Long

    companion object {
        val System = Clock { java.lang.System.currentTimeMillis() }
    }
}

sealed interface RideEvent {
    data object BookAgain : RideEvent
}

/**
 * Searching -> driver found / tracking -> on trip -> completed (prompt 07 screens 3-6).
 * Live over `private-ride.{id}`; polls `GET /rides/{id}` every 5 s while the socket is down.
 */
@HiltViewModel
class RideViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val tracker: RideTracker,
    private val rides: RideRepository,
    private val lookups: LookupRepository,
    private val location: LocationAccess,
    private val draftStore: BookingDraftStore,
    networkMonitor: NetworkMonitor,
) : ViewModel() {

    internal var clock: Clock = Clock.System

    private val rideId: Long = checkNotNull(savedStateHandle.get<Long>(ARG_RIDE_ID)) { "rideId missing" }

    private val _uiState = MutableStateFlow(RideUiState(rideId = rideId, nowMillis = clock.now()))
    val uiState: StateFlow<RideUiState> = _uiState.asStateFlow()

    private val _events = Channel<RideEvent>(Channel.BUFFERED)
    val events: Flow<RideEvent> = _events.receiveAsFlow()

    private var trackJob: Job? = null

    init {
        viewModelScope.launch { networkMonitor.isOnline.collect { on -> _uiState.update { it.copy(isOnline = on) } } }
        viewModelScope.launch { location.gpsEnabled.collect { on -> _uiState.update { it.copy(gpsEnabled = on) } } }
        viewModelScope.launch {
            lookups.config.collect { c -> _uiState.update { it.copy(lguHotline = c.lguHotline, emergencyNumber = c.emergencyNumber) } }
        }
        startTracking()
        // 1 s ticker for "Last updated X s ago".
        viewModelScope.launch {
            while (isActive) {
                delay(1_000)
                if (_uiState.value.stage.isFinished) break
                _uiState.update { it.copy(nowMillis = clock.now()) }
            }
        }
    }

    private fun startTracking() {
        trackJob?.cancel()
        trackJob = viewModelScope.launch {
            tracker.track(rideId).collect { update ->
                _uiState.update { RideReducer.reduce(it, update, clock.now()) }
                if (_uiState.value.stage.isFinished) trackJob?.cancel()
            }
        }
    }

    fun retry() {
        _uiState.update { it.copy(loadError = null) }
        startTracking()
    }

    // ---- Cancel ----

    fun askCancel() = _uiState.update { it.copy(showCancelDialog = true) }

    fun dismissCancel() = _uiState.update { it.copy(showCancelDialog = false) }

    fun cancel(reason: String?) {
        _uiState.update { it.copy(showCancelDialog = false, cancelling = true, actionMessage = null) }
        viewModelScope.launch {
            when (val r = rides.cancel(rideId, reason)) {
                is ApiResult.Success -> _uiState.update { RideReducer.applySnapshot(it, r.data, clock.now()).copy(cancelling = false) }
                is ApiResult.Failure -> _uiState.update { it.copy(cancelling = false, actionMessage = r.error.toUiText()) }
            }
        }
    }

    // ---- SOS ----

    fun askSos() = _uiState.update { it.copy(sos = SosState.Confirming) }

    fun dismissSos() = _uiState.update { it.copy(sos = SosState.Idle) }

    fun sendSos() {
        _uiState.update { it.copy(sos = SosState.Sending) }
        viewModelScope.launch {
            val s = _uiState.value
            val here = location.current()?.point ?: s.driverPosition ?: s.ride?.pickup?.point
            val emergency = s.emergencyNumber
            if (here == null) {
                _uiState.update { it.copy(sos = SosState.Failed(UiText.Res(R.string.sos_no_location), emergency)) }
                return@launch
            }
            when (val r = rides.sos(rideId, here)) {
                is ApiResult.Success -> _uiState.update {
                    it.copy(sos = SosState.Sent(r.data.message, r.data.lguHotline ?: s.lguHotline, r.data.emergencyNumber ?: emergency))
                }
                is ApiResult.Failure -> _uiState.update { it.copy(sos = SosState.Failed(r.error.toUiText(), emergency)) }
            }
        }
    }

    // ---- Rating ----

    fun onRatingChange(score: Int) = _uiState.update { it.copy(ratingScore = score.coerceIn(1, 5)) }

    fun onCommentChange(value: String) = _uiState.update { it.copy(ratingComment = value.take(500)) }

    fun submitRating() {
        val s = _uiState.value
        if (s.ratingScore !in 1..5) {
            _uiState.update { it.copy(actionMessage = UiText.Res(R.string.rate_pick_stars)) }
            return
        }
        _uiState.update { it.copy(ratingSubmitting = true, actionMessage = null) }
        viewModelScope.launch {
            when (val r = rides.rate(rideId, s.ratingScore, s.ratingComment)) {
                is ApiResult.Success -> _uiState.update { it.copy(ratingSubmitting = false, rated = true) }
                is ApiResult.Failure -> _uiState.update {
                    if (r.error.code == ApiErrorCode.ALREADY_RATED) it.copy(ratingSubmitting = false, rated = true)
                    else it.copy(ratingSubmitting = false, actionMessage = r.error.toUiText())
                }
            }
        }
    }

    fun dismissMessage() = _uiState.update { it.copy(actionMessage = null) }

    fun bookAgain() {
        draftStore.resetForNextRide()
        viewModelScope.launch { _events.send(RideEvent.BookAgain) }
    }

    companion object {
        const val ARG_RIDE_ID = "rideId"
    }
}
