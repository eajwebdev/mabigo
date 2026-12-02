package ph.mabinay.mabigo.core.map

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.PointF
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.Gravity
import android.view.MotionEvent
import android.view.ViewConfiguration
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.toArgb
import androidx.lifecycle.Lifecycle
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapLibreMapOptions
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.layers.FillLayer
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.PropertyFactory.fillColor
import org.maplibre.android.style.layers.PropertyFactory.fillOpacity
import org.maplibre.android.style.layers.PropertyFactory.iconAllowOverlap
import org.maplibre.android.style.layers.PropertyFactory.iconAnchor
import org.maplibre.android.style.layers.PropertyFactory.iconIgnorePlacement
import org.maplibre.android.style.layers.PropertyFactory.iconImage
import org.maplibre.android.style.layers.PropertyFactory.iconRotate
import org.maplibre.android.style.layers.PropertyFactory.iconRotationAlignment
import org.maplibre.android.style.layers.PropertyFactory.lineCap
import org.maplibre.android.style.layers.PropertyFactory.lineColor
import org.maplibre.android.style.layers.PropertyFactory.lineJoin
import org.maplibre.android.style.layers.PropertyFactory.lineWidth
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.LineString
import org.maplibre.geojson.Point
import org.maplibre.geojson.Polygon
import ph.mabinay.mabigo.core.designsystem.theme.MabiColors
import ph.mabinay.mabigo.core.model.GeoPoint
import kotlin.math.hypot

/** MapLibre needs its native library; unit tests (Robolectric) do not have it. */
internal object MapLibreRuntime {
    private var available: Boolean? = null

    fun isAvailable(context: Context): Boolean = available ?: run {
        val ok = Build.FINGERPRINT != "robolectric" && try {
            MapLibre.getInstance(context.applicationContext)
            true
        } catch (e: LinkageError) {
            Log.w("MabiGoMap", "MapLibre is not available on this phone", e)
            false
        }
        ok.also { available = it }
    }
}

/** One MapView with the MabiGo layers: route, accuracy circle, user dot, pins and drivers. */
internal class MapScene(private val context: Context, private val styleUrl: String) {
    /** Non-null when the layers can be updated. */
    var style by mutableStateOf<Style?>(null)
        private set

    var onClick: ((GeoPoint) -> Unit)? = null
    var onPickupMoved: ((GeoPoint) -> Unit)? = null

    private val density = context.resources.displayMetrics.density
    private val handler = Handler(Looper.getMainLooper())
    private var mapView: MapView? = null
    private var map: MapLibreMap? = null
    private var camera: MabiGoCamera? = null
    private var state = Lifecycle.State.INITIALIZED
    private var realStyleLoaded = false

    // ---------------------------------------------------------------- view

    fun create(camera: MabiGoCamera): MapView {
        this.camera = camera
        val (point, zoom) = camera.snapshot()
        val options = MapLibreMapOptions.createFromAttributes(context)
            .camera(camera.position(point, zoom))
            .textureMode(true) // draws correctly under Compose transitions and rounded sheets
            .logoEnabled(false)
            .attributionGravity(Gravity.BOTTOM or Gravity.START)
            .compassEnabled(false)
            .rotateGesturesEnabled(false)
            .tiltGesturesEnabled(false)
            .minZoomPreference(MIN_ZOOM)
        return MapView(context, options).also { view ->
            mapView = view
            view.onCreate(null)
            view.addOnDidFailLoadingMapListener { onStyleFailed(it) }
            view.getMapAsync { ready ->
                if (mapView !== view) return@getMapAsync
                map = ready
                ready.uiSettings.setAttributionTintColor(MabiColors.Slate.toArgb())
                ready.addOnMapClickListener { at -> onClick?.let { it(at.toGeoPoint()) } != null }
                loadStyle()
                applyViewport(camera.viewport)
                camera.map = ready
            }
            enablePickupDrag(view)
        }
    }

    fun onLifecycle(event: Lifecycle.Event) {
        val view = mapView ?: return
        when (event) {
            Lifecycle.Event.ON_START -> { view.onStart(); state = Lifecycle.State.STARTED }
            Lifecycle.Event.ON_RESUME -> { view.onResume(); state = Lifecycle.State.RESUMED }
            Lifecycle.Event.ON_PAUSE -> { view.onPause(); state = Lifecycle.State.STARTED }
            Lifecycle.Event.ON_STOP -> { view.onStop(); state = Lifecycle.State.CREATED }
            else -> Unit
        }
    }

    fun release() {
        val view = mapView ?: return
        camera?.snapshot()
        camera?.map = null
        mapView = null
        map = null
        style = null
        handler.removeCallbacksAndMessages(null)
        if (state == Lifecycle.State.RESUMED) view.onPause()
        if (state.isAtLeast(Lifecycle.State.STARTED)) view.onStop()
        view.onDestroy()
    }

    fun applyViewport(viewport: MabiGoCamera.Viewport) {
        val m = map ?: return
        m.moveCamera(CameraUpdateFactory.paddingTo(viewport.left.toDouble(), viewport.top.toDouble(), viewport.right.toDouble(), viewport.bottom.toDouble()))
        val margin = (8 * density).toInt()
        m.uiSettings.setAttributionMargins(margin, 0, 0, viewport.bottom.toInt() + margin)
    }

    // ---------------------------------------------------------------- style

    private fun loadStyle() {
        val m = map ?: return
        style = null
        m.setStyle(Style.Builder().fromUri(styleUrl)) { loaded ->
            realStyleLoaded = true
            show(loaded)
        }
    }

    /** No internet on the very first start: plain background with pins, and try the streets again soon. */
    private fun onStyleFailed(reason: String?) {
        if (realStyleLoaded) return
        Log.w("MabiGoMap", "Map style failed: $reason")
        map?.setStyle(Style.Builder().fromJson(BLANK_STYLE)) { show(it) }
        handler.removeCallbacksAndMessages(null)
        handler.postDelayed({ loadStyle() }, STYLE_RETRY_MS)
    }

    private fun show(loaded: Style) {
        if (map == null) return
        loaded.addImage(DROPOFF, vectorToBitmap(context, R.drawable.map_dropoff_pin))
        loaded.addImage(PICKUP, vectorToBitmap(context, R.drawable.map_pickup_pin))
        loaded.addImage(USER, vectorToBitmap(context, R.drawable.map_user_dot))
        loaded.addImage(DRIVERS, vectorToBitmap(context, R.drawable.map_driver_marker))
        listOf(ROUTE, ACCURACY, USER, DROPOFF, PICKUP, DRIVERS).forEach { loaded.addSource(GeoJsonSource(it, EMPTY)) }

        loaded.addLayer(
            LineLayer(ROUTE, ROUTE).withProperties(lineColor(MabiColors.Pink.toArgb()), lineWidth(5f), lineCap("round"), lineJoin("round")),
        )
        loaded.addLayer(FillLayer(ACCURACY, ACCURACY).withProperties(fillColor(MabiColors.DeepNavy.toArgb()), fillOpacity(0.14f)))
        loaded.addLayer(symbols(USER, "center"))
        loaded.addLayer(symbols(DROPOFF, "bottom"))
        loaded.addLayer(symbols(PICKUP, "bottom"))
        loaded.addLayer(symbols(DRIVERS, "center").withProperties(iconRotate(Expression.get(ROTATION)), iconRotationAlignment("map")))
        style = loaded
    }

    private fun symbols(id: String, anchor: String) = SymbolLayer(id, id).withProperties(
        iconImage(id), iconAnchor(anchor), iconAllowOverlap(true), iconIgnorePlacement(true),
    )

    // ---------------------------------------------------------------- data

    fun setRoute(points: List<GeoPoint>) =
        set(ROUTE, if (points.size >= 2) FeatureCollection.fromFeature(Feature.fromGeometry(LineString.fromLngLats(points.map { it.toPoint() }))) else EMPTY)

    fun setUser(point: GeoPoint?, accuracyMeters: Float?) {
        setPoint(USER, point)
        val circle = if (point != null && accuracyMeters != null && accuracyMeters > 0f) {
            (0..CIRCLE_STEPS).map { MarkerMath.offset(point, accuracyMeters.toDouble(), it * 360.0 / CIRCLE_STEPS).toPoint() }
        } else {
            null
        }
        set(ACCURACY, circle?.let { FeatureCollection.fromFeature(Feature.fromGeometry(Polygon.fromLngLats(listOf(it)))) } ?: EMPTY)
    }

    fun setDropOff(point: GeoPoint?) = setPoint(DROPOFF, point)

    fun setPickup(point: GeoPoint?) {
        pickup = point
        if (!dragging) setPoint(PICKUP, point)
    }

    fun setDrivers(drivers: List<Pair<GeoPoint, Float>>) = set(
        DRIVERS,
        FeatureCollection.fromFeatures(drivers.map { (at, rotation) -> Feature.fromGeometry(at.toPoint()).apply { addNumberProperty(ROTATION, rotation) } }),
    )

    private fun setPoint(id: String, point: GeoPoint?) =
        set(id, point?.let { FeatureCollection.fromFeature(Feature.fromGeometry(it.toPoint())) } ?: EMPTY)

    private fun set(id: String, data: FeatureCollection) {
        val s = style ?: return
        if (s.isFullyLoaded || map?.style === s) s.getSourceAs<GeoJsonSource>(id)?.setGeoJson(data)
    }

    // ---------------------------------------------------------------- dragging the pickup pin

    private var pickup: GeoPoint? = null
    private var dragging = false
    private var grab = PointF()
    private var down = PointF()

    @SuppressLint("ClickableViewAccessibility") // the pin can also be set by search or "Use my location"
    private fun enablePickupDrag(view: MapView) {
        val slop = ViewConfiguration.get(context).scaledTouchSlop
        view.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    val pin = pickup?.takeIf { onPickupMoved != null }?.let { map?.projection?.toScreenLocation(it.toLatLng()) }
                    dragging = pin != null &&
                        event.x in (pin.x - PIN_HALF_WIDTH_DP * density)..(pin.x + PIN_HALF_WIDTH_DP * density) &&
                        event.y in (pin.y - PIN_HEIGHT_DP * density)..(pin.y + PIN_BELOW_DP * density)
                    if (dragging && pin != null) {
                        grab = PointF(event.x - pin.x, event.y - pin.y)
                        down = PointF(event.x, event.y)
                        view.parent?.requestDisallowInterceptTouchEvent(true)
                    }
                }
                MotionEvent.ACTION_MOVE -> if (dragging) at(event)?.let { setPoint(PICKUP, it) }
                MotionEvent.ACTION_UP -> if (dragging) {
                    dragging = false
                    val target = at(event)
                    if (target != null && hypot(event.x - down.x, event.y - down.y) > slop) onPickupMoved?.invoke(target) else setPoint(PICKUP, pickup)
                    return@setOnTouchListener true
                }
                MotionEvent.ACTION_CANCEL -> if (dragging) {
                    dragging = false
                    setPoint(PICKUP, pickup)
                }
            }
            dragging
        }
    }

    private fun at(event: MotionEvent): GeoPoint? =
        map?.projection?.fromScreenLocation(PointF(event.x - grab.x, event.y - grab.y))?.toGeoPoint()

    private fun GeoPoint.toPoint(): Point = Point.fromLngLat(longitude, latitude)

    private companion object {
        const val ROUTE = "mabigo-route"
        const val ACCURACY = "mabigo-accuracy"
        const val USER = "mabigo-user"
        const val DROPOFF = "mabigo-dropoff"
        const val PICKUP = "mabigo-pickup"
        const val DRIVERS = "mabigo-drivers"
        const val ROTATION = "rotation"
        const val MIN_ZOOM = 8.0
        const val CIRCLE_STEPS = 48
        const val STYLE_RETRY_MS = 15_000L
        const val PIN_HALF_WIDTH_DP = 28f
        const val PIN_HEIGHT_DP = 60f
        const val PIN_BELOW_DP = 14f
        const val BLANK_STYLE = """{"version":8,"sources":{},"layers":[{"id":"bg","type":"background","paint":{"background-color":"#eceef4"}}]}"""
        val EMPTY: FeatureCollection = FeatureCollection.fromFeatures(emptyList<Feature>())
    }
}
