package ph.mabinay.mabigo.core.map

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.JointType
import com.google.android.gms.maps.model.MapStyleOptions
import com.google.android.gms.maps.model.RoundCap
import com.google.maps.android.compose.CameraPositionState
import com.google.maps.android.compose.Circle
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.GoogleMapComposable
import com.google.maps.android.compose.MapProperties
import com.google.maps.android.compose.MapUiSettings
import com.google.maps.android.compose.Marker
import com.google.maps.android.compose.MarkerState
import com.google.maps.android.compose.Polyline
import com.google.maps.android.compose.rememberCameraPositionState
import com.google.maps.android.compose.rememberUpdatedMarkerState
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filter
import ph.mabinay.mabigo.core.designsystem.theme.MabiColors
import ph.mabinay.mabigo.core.model.GeoPoint

/** A live driver on the map (passenger tracking, admin-like overviews). */
data class DriverMarker(
    val id: String,
    val position: GeoPoint,
    /** GPS bearing; null = derive from movement. */
    val bearing: Float?,
    val title: String? = null,
    /** When the position was recorded (ms); null = when it reached the app. Drives smoothing. */
    val recordedAtMillis: Long? = null,
)

object MabiGoMapDefaults {
    const val CITY_ZOOM = 14f
    const val STREET_ZOOM = 17f

    fun cameraAt(point: GeoPoint, zoom: Float = STREET_ZOOM): CameraPosition =
        CameraPosition.fromLatLngZoom(point.toLatLng(), zoom)
}

@Composable
fun rememberMabiGoCameraState(start: GeoPoint = GeoPoint.MABINAY_CENTER, zoom: Float = MabiGoMapDefaults.CITY_ZOOM): CameraPositionState =
    rememberCameraPositionState { position = MabiGoMapDefaults.cameraAt(start, zoom) }

/**
 * The MabiGo map (Google Maps via maps-compose) with the muted MabiGo style so pink/navy markers stand out.
 *
 * @param userLocation blue-ish "you are here" dot (+ accuracy circle when [userAccuracyMeters] is set)
 * @param pickup pink pickup pin; draggable when [onPickupMoved] is not null (called when the drag ends)
 * @param dropOff navy drop-off pin
 * @param route polyline (e.g. driver -> pickup, pickup -> drop-off)
 * @param drivers animated driver markers (interpolated ~1 s, rotated to bearing)
 * @param content extra map content (markers, circles) inside the GoogleMap scope
 */
@Composable
fun MabiGoMap(
    modifier: Modifier = Modifier,
    cameraPositionState: CameraPositionState = rememberMabiGoCameraState(),
    userLocation: GeoPoint? = null,
    userAccuracyMeters: Float? = null,
    pickup: GeoPoint? = null,
    onPickupMoved: ((GeoPoint) -> Unit)? = null,
    dropOff: GeoPoint? = null,
    route: List<GeoPoint> = emptyList(),
    drivers: List<DriverMarker> = emptyList(),
    onMapClick: ((GeoPoint) -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(),
    content: (@Composable @GoogleMapComposable () -> Unit)? = null,
) {
    val context = LocalContext.current
    val inPreview = LocalInspectionMode.current
    val properties = remember {
        MapProperties(
            mapStyleOptions = if (inPreview) null else MapStyleOptions.loadRawResourceStyle(context, R.raw.mabigo_map_style),
            isMyLocationEnabled = false, // MabiGo draws its own user dot (no permission coupling)
            minZoomPreference = 9f,
            isBuildingEnabled = false,
            isIndoorEnabled = false,
        )
    }
    val uiSettings = remember {
        MapUiSettings(
            zoomControlsEnabled = false,
            mapToolbarEnabled = false,
            myLocationButtonEnabled = false,
            compassEnabled = true,
            indoorLevelPickerEnabled = false,
        )
    }

    GoogleMap(
        modifier = modifier,
        cameraPositionState = cameraPositionState,
        properties = properties,
        uiSettings = uiSettings,
        contentPadding = contentPadding,
        onMapClick = onMapClick?.let { click -> { latLng -> click(latLng.toGeoPoint()) } },
    ) {
        if (route.size >= 2) {
            Polyline(
                points = route.map { it.toLatLng() },
                color = MabiColors.Pink,
                width = 12f,
                jointType = JointType.ROUND,
                startCap = RoundCap(),
                endCap = RoundCap(),
                zIndex = 0.5f,
            )
        }

        if (userLocation != null) {
            if (userAccuracyMeters != null && userAccuracyMeters > 0f) {
                Circle(
                    center = userLocation.toLatLng(),
                    radius = userAccuracyMeters.toDouble(),
                    fillColor = MabiColors.DeepNavy.copy(alpha = 0.12f),
                    strokeColor = MabiColors.DeepNavy.copy(alpha = 0.35f),
                    strokeWidth = 2f,
                    zIndex = 0.6f,
                )
            }
            Marker(
                state = rememberUpdatedMarkerState(position = userLocation.toLatLng()),
                icon = rememberMapIcon(R.drawable.map_user_dot),
                anchor = Offset(0.5f, 0.5f),
                flat = true,
                zIndex = 1f,
            )
        }

        if (dropOff != null) {
            Marker(
                state = rememberUpdatedMarkerState(position = dropOff.toLatLng()),
                icon = rememberMapIcon(R.drawable.map_dropoff_pin),
                anchor = Offset(0.5f, 1f),
                zIndex = 2f,
            )
        }

        if (pickup != null) {
            PickupPin(pickup, onPickupMoved)
        }

        drivers.forEach { driver ->
            key(driver.id) {
                AnimatedDriverMarker(position = driver.position, bearing = driver.bearing, title = driver.title, recordedAtMillis = driver.recordedAtMillis)
            }
        }

        content?.invoke()
    }
}

@Composable
@GoogleMapComposable
private fun PickupPin(pickup: GeoPoint, onPickupMoved: ((GeoPoint) -> Unit)?) {
    val state = remember { MarkerState(pickup.toLatLng()) }
    val callback by rememberUpdatedState(onPickupMoved)

    // External updates (GPS fix, search result) move the pin unless the user is dragging it.
    LaunchedEffect(pickup) {
        if (!state.isDragging) state.position = pickup.toLatLng()
    }
    // Report the final position when a drag ends.
    LaunchedEffect(state) {
        snapshotFlow { state.isDragging }
            .drop(1)
            .filter { dragging -> !dragging }
            .collect { callback?.invoke(state.position.toGeoPoint()) }
    }
    Marker(
        state = state,
        draggable = onPickupMoved != null,
        icon = rememberMapIcon(R.drawable.map_pickup_pin),
        anchor = Offset(0.5f, 1f),
        zIndex = 2.5f,
    )
}
