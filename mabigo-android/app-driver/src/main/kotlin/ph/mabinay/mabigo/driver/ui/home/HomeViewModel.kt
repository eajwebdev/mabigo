package ph.mabinay.mabigo.driver.ui.home

import androidx.activity.result.IntentSenderRequest
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import ph.mabinay.mabigo.core.datastore.SettingsStore
import ph.mabinay.mabigo.core.location.GpsCheckResult
import ph.mabinay.mabigo.core.location.LocationAccuracy
import ph.mabinay.mabigo.core.location.LocationClient
import ph.mabinay.mabigo.core.location.LocationPermissionStatus
import ph.mabinay.mabigo.core.network.ApiResult
import ph.mabinay.mabigo.core.network.NetworkMonitor
import ph.mabinay.mabigo.core.realtime.RealtimeClient
import ph.mabinay.mabigo.core.realtime.RealtimeConnectionState
import ph.mabinay.mabigo.core.ui.ConnectionStatus
import ph.mabinay.mabigo.core.ui.UiText
import ph.mabinay.mabigo.core.ui.toUiText
import ph.mabinay.mabigo.driver.R
import ph.mabinay.mabigo.driver.data.Availability
import ph.mabinay.mabigo.driver.data.DeviceAccess
import ph.mabinay.mabigo.driver.data.DriverAccount
import ph.mabinay.mabigo.driver.data.DriverRides
import ph.mabinay.mabigo.driver.data.DriverSelfDto
import ph.mabinay.mabigo.driver.data.StatsDto
import ph.mabinay.mabigo.driver.domain.ApprovalGate
import ph.mabinay.mabigo.driver.domain.GateDestination
import ph.mabinay.mabigo.driver.domain.LicenseBanner
import ph.mabinay.mabigo.driver.domain.licenseBanner
import ph.mabinay.mabigo.driver.tracking.OnlineModeStore
import ph.mabinay.mabigo.driver.tracking.TrackingStateStore
import ph.mabinay.mabigo.driver.tracking.stopReason
import javax.inject.Inject

data class HomeUiState(
    val self: DriverSelfDto? = null,
    val stats: StatsDto? = null,
    val online: Boolean = false,
    val switching: Boolean = false,
    val message: UiText? = null,
    val isOnline: Boolean = true,
    val gpsEnabled: Boolean = true,
    val licenseBanner: LicenseBanner = LicenseBanner.None,
    val licenseDaysLeft: Int? = null,
    val queued: Int = 0,
    val showBackgroundLocationCard: Boolean = false,
    /** Socket connected (offers arrive instantly); else they are polled every 5 s. */
    val socketLive: Boolean = false,
    /** No socket server configured: offers are always polled, and that is the normal mode. */
    val pollingOnly: Boolean = false,
    /** Last successful call to the API while online (location batch, heartbeat, offer poll). */
    val lastContactAtMillis: Long? = null,
    val nowMillis: Long = 0,
) {
    val connection: ConnectionStatus
        get() = ConnectionStatus.of(socketLive, isOnline, lastContactAtMillis?.let { ((nowMillis - it) / 1000).coerceAtLeast(0) }, pollingOnly)
}

sealed interface HomeEvent {
    data object RequestLocationPermission : HomeEvent
    data object RequestNotificationPermission : HomeEvent
    data class ResolveGps(val request: IntentSenderRequest) : HomeEvent
    data object StartService : HomeEvent
    data object StopService : HomeEvent
    data object ShowBatteryGuide : HomeEvent
    data class Gate(val destination: GateDestination) : HomeEvent
    data class OpenTrip(val rideId: Long) : HomeEvent
}

/** Approved driver's Home (prompt 08 screen 4). Anyone else is sent back through the gate. */
@HiltViewModel
class HomeViewModel @Inject constructor(
    private val account: DriverAccount,
    private val availability: Availability,
    private val rides: DriverRides,
    private val location: LocationClient,
    private val device: DeviceAccess,
    private val tracking: TrackingStateStore,
    private val onlineMode: OnlineModeStore,
    private val settings: SettingsStore,
    networkMonitor: NetworkMonitor,
    realtime: RealtimeClient,
) : ViewModel() {
    private val _uiState = MutableStateFlow(HomeUiState(self = account.self.value))
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()
    private val _events = Channel<HomeEvent>(Channel.BUFFERED)
    val events: Flow<HomeEvent> = _events.receiveAsFlow()

    init {
        viewModelScope.launch { networkMonitor.isOnline.collect { on -> _uiState.update { it.copy(isOnline = on) } } }
        viewModelScope.launch { device.gpsEnabled.collect { on -> _uiState.update { it.copy(gpsEnabled = on) } } }
        viewModelScope.launch { realtime.connectionState.collect { s -> _uiState.update { it.copy(socketLive = s.isConnected, pollingOnly = s is RealtimeConnectionState.Unavailable) } } }
        // 1 s ticker for "Offline: last updated N s ago" while online.
        viewModelScope.launch {
            tracking.state.map { it.running }.distinctUntilChanged().collectLatest { running ->
                while (running && isActive) {
                    _uiState.update { it.copy(nowMillis = System.currentTimeMillis()) }
                    delay(1_000)
                }
            }
        }
        viewModelScope.launch {
            tracking.state.collect { t ->
                _uiState.update {
                    it.copy(
                        online = t.running, queued = t.queued, lastContactAtMillis = t.lastContactAtMillis,
                        nowMillis = System.currentTimeMillis(), switching = if (it.online != t.running) false else it.switching,
                    )
                }
                // Heartbeat said NOT_APPROVED / SUSPENDED / LICENSE_EXPIRED: show the matching screen.
                if (t.stopReason != null) {
                    tracking.update { it.copy(stopReason = null) }
                    refresh()
                }
            }
        }
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            when (val r = account.refresh()) {
                is ApiResult.Success -> {
                    val dest = ApprovalGate.destination(true, r.data)
                    if (dest != GateDestination.Home) {
                        if (tracking.state.value.running) _events.send(HomeEvent.StopService)
                        _events.send(HomeEvent.Gate(dest))
                        return@launch
                    }
                    val days = r.data.license.daysUntilExpiry
                    _uiState.update {
                        it.copy(
                            self = r.data, licenseBanner = licenseBanner(days), licenseDaysLeft = days,
                            showBackgroundLocationCard = device.needsBackgroundLocation() && !device.hasBackgroundLocation(),
                        )
                    }
                    val ride = (rides.activeRide() as? ApiResult.Success)?.data
                    if (ride != null) resumeTracking() else reconcileOnlineMode()
                    ride?.let { _events.send(HomeEvent.OpenTrip(it.id)) }
                    (account.stats() as? ApiResult.Success)?.data?.let { s -> _uiState.update { it.copy(stats = s) } }
                }
                is ApiResult.Failure -> {
                    if (r.error is ph.mabinay.mabigo.core.network.error.ApiError.Unauthenticated) _events.send(HomeEvent.Gate(GateDestination.Login))
                    else _uiState.update { it.copy(message = r.error.toUiText()) }
                }
            }
        }
    }

    /** Online mode survives restarts, but the service only starts from a tap: tidy up if it is gone. */
    private suspend fun reconcileOnlineMode() {
        if (onlineMode.current() && !tracking.state.value.running) {
            onlineMode.set(false)
            availability.goOffline()
        }
    }

    /**
     * Android closed the app during a ride (crash, update, battery saver): the passenger and the LGU are still
     * following this trip, and the driver has just opened the app, so tracking continues without another tap.
     */
    private suspend fun resumeTracking() {
        if (tracking.state.value.running || device.locationPermission() != LocationPermissionStatus.Precise) return
        onlineMode.set(true)
        _events.send(HomeEvent.StartService)
    }

    fun toggleOnline() {
        if (_uiState.value.switching) return
        if (_uiState.value.online) {
            _uiState.update { it.copy(switching = true) }
            viewModelScope.launch { _events.send(HomeEvent.StopService) }
            return
        }
        _uiState.update { it.copy(switching = true, message = null) }
        viewModelScope.launch {
            if (device.locationPermission() != LocationPermissionStatus.Precise) _events.send(HomeEvent.RequestLocationPermission)
            else _events.send(HomeEvent.RequestNotificationPermission)
        }
    }

    fun onPermission(status: LocationPermissionStatus) {
        if (!_uiState.value.switching) return
        if (status != LocationPermissionStatus.Precise) {
            _uiState.update { it.copy(switching = false, message = UiText.Res(R.string.home_need_precise_location)) }
            return
        }
        viewModelScope.launch { _events.send(HomeEvent.RequestNotificationPermission) }
    }

    fun onNotificationsAnswered() {
        if (!_uiState.value.switching) return
        viewModelScope.launch {
            when (val g = device.checkGps()) {
                is GpsCheckResult.Resolvable -> _events.send(HomeEvent.ResolveGps(g.request))
                GpsCheckResult.Enabled -> goOnline()
                GpsCheckResult.Unavailable -> _uiState.update { it.copy(switching = false, message = UiText.Res(R.string.home_need_gps)) }
            }
        }
    }

    fun onGpsResult(enabled: Boolean) {
        if (!_uiState.value.switching) return
        if (enabled) viewModelScope.launch { goOnline() } else _uiState.update { it.copy(switching = false, message = UiText.Res(R.string.home_need_gps)) }
    }

    fun onTurnOnGps() {
        viewModelScope.launch { (device.checkGps() as? GpsCheckResult.Resolvable)?.let { _events.send(HomeEvent.ResolveGps(it.request)) } }
    }

    private suspend fun goOnline() {
        val fix = runCatching { location.currentLocation(LocationAccuracy.High, 8_000) }.getOrNull()
        when (val r = availability.goOnline(fix)) {
            is ApiResult.Success -> {
                onlineMode.set(true)
                _events.send(HomeEvent.StartService)
                if (!settings.settings.first().batteryGuideShown) _events.send(HomeEvent.ShowBatteryGuide)
            }
            is ApiResult.Failure -> {
                _uiState.update { it.copy(switching = false, message = r.error.toUiText()) }
                if (r.error.stopReason() != null) refresh()
            }
        }
    }

    fun onBackgroundAnswered() = _uiState.update { it.copy(showBackgroundLocationCard = device.needsBackgroundLocation() && !device.hasBackgroundLocation()) }
}
