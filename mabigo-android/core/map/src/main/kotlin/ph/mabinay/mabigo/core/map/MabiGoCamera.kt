package ph.mabinay.mabigo.core.map

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.suspendCancellableCoroutine
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.maps.MapLibreMap
import ph.mabinay.mabigo.core.model.GeoPoint
import kotlin.coroutines.resume

object MabiGoMapDefaults {
    /** Zoom levels as people know them from web maps (the world is 256 dp wide at zoom 0). */
    const val CITY_ZOOM = 14f
    const val STREET_ZOOM = 17f
}

/** Where the map looks. Create it with [rememberMabiGoCamera] and pass it to [MabiGoMap]. */
@Stable
class MabiGoCamera internal constructor(start: GeoPoint, startZoom: Float) {
    /** Set while the map is on screen. */
    internal var map by mutableStateOf<MapLibreMap?>(null)
    internal var viewport = Viewport()

    /**
     * The free map area in dp (width x height), observable. Changes when the panel under the map
     * grows or shrinks, so screens can key a [fit] on it and keep every pin in view.
     */
    var visibleAreaDp by mutableStateOf(0f to 0f)
        internal set

    private var lastPoint = start
    private var lastZoom = startZoom

    /** Last known centre and zoom (kept when the map leaves the screen). */
    internal fun snapshot(): Pair<GeoPoint, Float> {
        map?.cameraPosition?.let { p ->
            p.target?.let { lastPoint = it.toGeoPoint() }
            lastZoom = fromNativeZoom(p.zoom)
        }
        return lastPoint to lastZoom
    }

    /** Glide to [point]. */
    suspend fun animateTo(point: GeoPoint, zoom: Float = MabiGoMapDefaults.STREET_ZOOM - 1, durationMillis: Int = 600) {
        val map = snapshotFlow { map }.filterNotNull().first()
        suspendCancellableCoroutine { continuation ->
            map.animateCamera(
                CameraUpdateFactory.newCameraPosition(position(point, zoom)),
                durationMillis,
                object : MapLibreMap.CancelableCallback {
                    override fun onCancel() = finish()
                    override fun onFinish() = finish()
                    private fun finish() {
                        if (continuation.isActive) continuation.resume(Unit)
                    }
                },
            )
        }
    }

    /** Glide so that all [points] are visible (e.g. pickup and drop-off). */
    suspend fun fit(points: List<GeoPoint>, durationMillis: Int = 700) {
        if (points.isEmpty()) return
        snapshotFlow { map }.filterNotNull().first()
        val (center, zoom) = MapFit.fit(points, viewport.usableWidthDp, viewport.usableHeightDp)
        animateTo(center, zoom, durationMillis)
    }

    /** The point is shown in the middle of the area that the content padding leaves free. */
    internal fun position(point: GeoPoint, zoom: Float): CameraPosition = CameraPosition.Builder()
        .target(point.toLatLng())
        .zoom(toNativeZoom(zoom))
        .bearing(0.0)
        .tilt(0.0)
        .padding(viewport.left.toDouble(), viewport.top.toDouble(), viewport.right.toDouble(), viewport.bottom.toDouble())
        .build()

    /** Size and content padding of the map in px. */
    internal data class Viewport(
        val width: Int = 900, val height: Int = 900, val density: Float = 2.5f,
        val left: Float = 0f, val top: Float = 0f, val right: Float = 0f, val bottom: Float = 0f,
    ) {
        val usableWidthDp get() = ((width - left - right) / density).coerceAtLeast(80f)
        val usableHeightDp get() = ((height - top - bottom) / density).coerceAtLeast(80f)
    }
}

/** MapLibre uses 512 px tiles: its zoom is one lower for the same scale. */
internal fun toNativeZoom(zoom: Float): Double = zoom - 1.0
internal fun fromNativeZoom(zoom: Double): Float = (zoom + 1.0).toFloat()

@Composable
fun rememberMabiGoCamera(start: GeoPoint = GeoPoint.MABINAY_CENTER, zoom: Float = MabiGoMapDefaults.CITY_ZOOM): MabiGoCamera =
    rememberSaveable(saver = CameraSaver) { MabiGoCamera(start, zoom) }

private val CameraSaver = listSaver<MabiGoCamera, Double>(
    save = { camera ->
        val (point, zoom) = camera.snapshot()
        listOf(point.latitude, point.longitude, zoom.toDouble())
    },
    restore = { MabiGoCamera(GeoPoint(it[0], it[1]), it[2].toFloat()) },
)
