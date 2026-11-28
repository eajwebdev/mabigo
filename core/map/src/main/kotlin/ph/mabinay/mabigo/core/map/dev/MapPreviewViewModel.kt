package ph.mabinay.mabigo.core.map.dev

import android.content.Context
import androidx.activity.result.IntentSenderRequest
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import ph.mabinay.mabigo.core.location.GpsCheckResult
import ph.mabinay.mabigo.core.location.GpsSettings
import ph.mabinay.mabigo.core.location.LocationClient
import ph.mabinay.mabigo.core.location.LocationPermissionStatus
import ph.mabinay.mabigo.core.location.LocationPermissions
import ph.mabinay.mabigo.core.map.MapsApiKey
import ph.mabinay.mabigo.core.map.MarkerMath
import ph.mabinay.mabigo.core.model.GeoPoint
import ph.mabinay.mabigo.core.model.LocationFix
import javax.inject.Inject

data class MapPreviewUiState(
    val permission: LocationPermissionStatus = LocationPermissionStatus.Denied,
    val gpsEnabled: Boolean = true,
    val mapsKeyConfigured: Boolean = true,
    val user: LocationFix? = null,
    val pickup: GeoPoint? = null,
    val dropOff: GeoPoint? = null,
    val testDriver: GeoPoint? = null,
    val testDriverBearing: Float? = null,
    val route: List<GeoPoint> = emptyList(),
    val followUserOnce: Boolean = true,
)

/**
 * DEBUG map preview: user location (Fused), draggable pickup, drop-off, route, and a
 * simulated driver that moves every second so AnimatedDriverMarker can be checked.
 */
@HiltViewModel
class MapPreviewViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val locationClient: LocationClient,
    private val gpsSettings: GpsSettings,
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        MapPreviewUiState(
            permission = LocationPermissions.status(context),
            gpsEnabled = gpsSettings.isLocationEnabled(),
            mapsKeyConfigured = MapsApiKey.isConfigured(context),
        ),
    )
    val uiState: StateFlow<MapPreviewUiState> = _uiState.asStateFlow()

    private val _gpsResolution = Channel<IntentSenderRequest>(Channel.BUFFERED)

    /** One-shot: launch this with rememberGpsResolutionLauncher. */
    val gpsResolution: Flow<IntentSenderRequest> = _gpsResolution.receiveAsFlow()

    private var updatesJob: Job? = null

    init {
        viewModelScope.launch {
            gpsSettings.locationEnabled.collect { on -> _uiState.update { it.copy(gpsEnabled = on) } }
        }
        startSimulatedDriver()
        if (_uiState.value.permission != LocationPermissionStatus.Denied) startLocationUpdates()
    }

    fun onPermissionResult(status: LocationPermissionStatus) {
        _uiState.update { it.copy(permission = status) }
        if (status != LocationPermissionStatus.Denied) startLocationUpdates()
    }

    fun onTurnOnGps() {
        viewModelScope.launch {
            when (val result = gpsSettings.check()) {
                is GpsCheckResult.Resolvable -> _gpsResolution.send(result.request)
                GpsCheckResult.Enabled -> _uiState.update { it.copy(gpsEnabled = true) }
                GpsCheckResult.Unavailable -> Unit
            }
        }
    }

    fun onGpsResolutionResult(enabled: Boolean) {
        if (enabled) {
            _uiState.update { it.copy(gpsEnabled = true) }
            startLocationUpdates()
        }
    }

    fun onPickupMoved(point: GeoPoint) {
        _uiState.update { it.copy(pickup = point, route = routeFor(point, it.dropOff)) }
    }

    fun onMapClick(point: GeoPoint) {
        _uiState.update { it.copy(dropOff = point, route = routeFor(it.pickup, point)) }
    }

    fun onCameraCentered() = _uiState.update { it.copy(followUserOnce = false) }

    private fun startLocationUpdates() {
        updatesJob?.cancel()
        updatesJob = viewModelScope.launch {
            locationClient.locationUpdates(intervalMs = 5_000, minDistanceMeters = 5f)
                .catch { /* permission revoked or GPS gone: keep the last state */ }
                .collect { fix ->
                    _uiState.update { s ->
                        val pickup = s.pickup ?: fix.point
                        val dropOff = s.dropOff ?: MarkerMath.offset(fix.point, 900.0, 60.0)
                        s.copy(user = fix, pickup = pickup, dropOff = dropOff, route = routeFor(pickup, dropOff))
                    }
                }
        }
    }

    /** Test driver circling ~250 m around the pickup (or Mabinay), one step per second. */
    private fun startSimulatedDriver() {
        viewModelScope.launch {
            var angle = 0.0
            while (isActive) {
                val center = _uiState.value.pickup ?: GeoPoint.MABINAY_CENTER
                val next = MarkerMath.offset(center, 250.0, angle)
                _uiState.update { it.copy(testDriver = next, testDriverBearing = null) }
                angle = (angle + 15.0) % 360.0
                delay(1_000)
            }
        }
    }

    private fun routeFor(pickup: GeoPoint?, dropOff: GeoPoint?): List<GeoPoint> {
        if (pickup == null || dropOff == null) return emptyList()
        // Straight preview line with a midpoint; real routes come from the API later.
        return listOf(pickup, MarkerMath.lerp(pickup, dropOff, 0.5f), dropOff)
    }
}
