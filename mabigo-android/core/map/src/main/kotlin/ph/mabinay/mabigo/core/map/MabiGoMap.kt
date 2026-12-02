package ph.mabinay.mabigo.core.map

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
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

/**
 * The MabiGo map: MapLibre Native with OpenStreetMap data, no API key needed.
 * The look comes from `R.string.map_style_url` (any MapLibre style).
 *
 * @param userLocation navy "you are here" dot (+ accuracy circle when [userAccuracyMeters] is set)
 * @param pickup pink pickup pin; draggable when [onPickupMoved] is not null (called when the drag ends)
 * @param dropOff navy drop-off pin
 * @param route line (e.g. driver -> pickup, pickup -> drop-off)
 * @param drivers animated driver markers (interpolated, rotated to bearing)
 * @param contentPadding area covered by other UI; the camera centres on what is left
 */
@Composable
fun MabiGoMap(
    modifier: Modifier = Modifier,
    camera: MabiGoCamera = rememberMabiGoCamera(),
    userLocation: GeoPoint? = null,
    userAccuracyMeters: Float? = null,
    pickup: GeoPoint? = null,
    onPickupMoved: ((GeoPoint) -> Unit)? = null,
    dropOff: GeoPoint? = null,
    route: List<GeoPoint> = emptyList(),
    drivers: List<DriverMarker> = emptyList(),
    onMapClick: ((GeoPoint) -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(),
) {
    val context = LocalContext.current
    if (LocalInspectionMode.current || !MapLibreRuntime.isAvailable(context)) {
        Box(modifier.background(MabiColors.Line))
        return
    }

    val styleUrl = stringResource(R.string.map_style_url)
    val scene = remember { MapScene(context, styleUrl) }
    SideEffect {
        scene.onClick = onMapClick
        scene.onPickupMoved = onPickupMoved
    }

    BoxWithConstraints(modifier.clipToBounds().background(MabiColors.Line)) {
        val density = LocalDensity.current
        val direction = LocalLayoutDirection.current
        val viewport = with(density) {
            MabiGoCamera.Viewport(
                constraints.maxWidth, constraints.maxHeight, density.density,
                contentPadding.calculateLeftPadding(direction).toPx(), contentPadding.calculateTopPadding().toPx(),
                contentPadding.calculateRightPadding(direction).toPx(), contentPadding.calculateBottomPadding().toPx(),
            )
        }
        camera.viewport = viewport
        SideEffect { camera.visibleAreaDp = viewport.usableWidthDp to viewport.usableHeightDp }
        AndroidView(factory = { scene.create(camera) }, modifier = Modifier.fillMaxSize(), onRelease = { scene.release() })
        LaunchedEffect(viewport) { scene.applyViewport(viewport) }
    }

    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle, scene) {
        val observer = LifecycleEventObserver { _, event -> scene.onLifecycle(event) }
        lifecycle.addObserver(observer) // replays the events up to the current state
        onDispose { lifecycle.removeObserver(observer) }
    }

    val style = scene.style
    LaunchedEffect(style, route) { scene.setRoute(route) }
    LaunchedEffect(style, userLocation, userAccuracyMeters) { scene.setUser(userLocation, userAccuracyMeters) }
    LaunchedEffect(style, dropOff) { scene.setDropOff(dropOff) }
    LaunchedEffect(style, pickup) { scene.setPickup(pickup) }

    val motions = remember { mutableStateMapOf<String, MarkerMotion>() }
    drivers.forEach { driver ->
        key(driver.id) {
            val motion = rememberMarkerMotion(driver.position, driver.bearing, driver.recordedAtMillis)
            DisposableEffect(motion) {
                motions[driver.id] = motion
                onDispose { motions.remove(driver.id) }
            }
        }
    }
    LaunchedEffect(style) {
        snapshotFlow { motions.values.map { it.position to it.rotation } }.collect { scene.setDrivers(it) }
    }
}
