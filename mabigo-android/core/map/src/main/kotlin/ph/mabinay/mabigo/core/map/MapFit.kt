package ph.mabinay.mabigo.core.map

import ph.mabinay.mabigo.core.model.GeoPoint
import kotlin.math.PI
import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.tan

/** Web Mercator math for showing several points at once (pure, unit tested). */
internal object MapFit {
    private const val MAX_LATITUDE = 85.05112878
    private const val MIN_ZOOM = 9.0
    private const val MAX_ZOOM = 16.5

    /** Centre and zoom that show all [points] in a [widthDp] x [heightDp] area, with room for the pins. */
    fun fit(points: List<GeoPoint>, widthDp: Float, heightDp: Float): Pair<GeoPoint, Float> {
        val xs = points.map { x(it.longitude) }
        val ys = points.map { y(it.latitude) }
        val dx = (xs.max() - xs.min()).coerceAtLeast(1e-9)
        val dy = (ys.max() - ys.min()).coerceAtLeast(1e-9)
        val zoom = ln(minOf(widthDp * 0.7 / (dx * 256), heightDp * 0.5 / (dy * 256))) / ln(2.0)
        val centerY = (ys.max() + ys.min()) / 2
        val center = GeoPoint(Math.toDegrees(2 * atan(exp(PI * (1 - 2 * centerY))) - PI / 2), (xs.max() + xs.min()) / 2 * 360 - 180)
        return center to zoom.coerceIn(MIN_ZOOM, MAX_ZOOM).toFloat()
    }

    fun x(longitude: Double): Double = (longitude + 180) / 360

    fun y(latitude: Double): Double {
        val rad = Math.toRadians(latitude.coerceIn(-MAX_LATITUDE, MAX_LATITUDE))
        return (1 - ln(tan(rad) + 1 / cos(rad)) / PI) / 2
    }
}
