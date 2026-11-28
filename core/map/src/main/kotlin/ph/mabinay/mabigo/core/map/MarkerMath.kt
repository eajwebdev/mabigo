package ph.mabinay.mabigo.core.map

import ph.mabinay.mabigo.core.model.GeoPoint
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/** Pure geo math for marker animation (unit tested, no Android types). */
object MarkerMath {
    private const val EARTH_RADIUS_M = 6_371_008.8

    /** Linear interpolation between two points; takes the short way across the antimeridian. */
    fun lerp(from: GeoPoint, to: GeoPoint, fraction: Float): GeoPoint {
        val t = fraction.coerceIn(0f, 1f).toDouble()
        val lat = from.latitude + (to.latitude - from.latitude) * t
        var dLng = to.longitude - from.longitude
        if (dLng > 180) dLng -= 360 else if (dLng < -180) dLng += 360
        return GeoPoint(lat, normalizeLongitude(from.longitude + dLng * t))
    }

    /** Initial great-circle bearing from [from] to [to], 0..360 (0 = north, 90 = east). */
    fun bearingDegrees(from: GeoPoint, to: GeoPoint): Float {
        val lat1 = Math.toRadians(from.latitude)
        val lat2 = Math.toRadians(to.latitude)
        val dLng = Math.toRadians(to.longitude - from.longitude)
        val y = sin(dLng) * cos(lat2)
        val x = cos(lat1) * sin(lat2) - sin(lat1) * cos(lat2) * cos(dLng)
        return normalizeDegrees(Math.toDegrees(atan2(y, x)).toFloat())
    }

    /** Signed smallest rotation from [from] to [to] in degrees, in (-180, 180]. */
    fun shortestRotation(from: Float, to: Float): Float {
        var delta = (normalizeDegrees(to) - normalizeDegrees(from)) % 360f
        if (delta > 180f) delta -= 360f
        if (delta <= -180f) delta += 360f
        return delta
    }

    /** Rotation interpolation that turns the short way (350 -> 10 goes through 0, not 180). */
    fun lerpRotation(from: Float, to: Float, fraction: Float): Float =
        normalizeDegrees(from + shortestRotation(from, to) * fraction.coerceIn(0f, 1f))

    /** Haversine distance in meters. */
    fun distanceMeters(a: GeoPoint, b: GeoPoint): Double {
        val dLat = Math.toRadians(b.latitude - a.latitude)
        val dLng = Math.toRadians(b.longitude - a.longitude)
        val h = sin(dLat / 2) * sin(dLat / 2) +
            cos(Math.toRadians(a.latitude)) * cos(Math.toRadians(b.latitude)) * sin(dLng / 2) * sin(dLng / 2)
        return 2 * EARTH_RADIUS_M * atan2(sqrt(h), sqrt(1 - h))
    }

    /** Point [distanceMeters] away from [origin] towards [bearingDeg] (used by the map preview). */
    fun offset(origin: GeoPoint, distanceMeters: Double, bearingDeg: Double): GeoPoint {
        val d = distanceMeters / EARTH_RADIUS_M
        val brg = Math.toRadians(bearingDeg)
        val lat1 = Math.toRadians(origin.latitude)
        val lng1 = Math.toRadians(origin.longitude)
        val lat2 = kotlin.math.asin(sin(lat1) * cos(d) + cos(lat1) * sin(d) * cos(brg))
        val lng2 = lng1 + atan2(sin(brg) * sin(d) * cos(lat1), cos(d) - sin(lat1) * sin(lat2))
        return GeoPoint(Math.toDegrees(lat2), normalizeLongitude(Math.toDegrees(lng2)))
    }

    fun normalizeDegrees(deg: Float): Float {
        val r = deg % 360f
        return if (r < 0) r + 360f else r
    }

    private fun normalizeLongitude(lng: Double): Double {
        var l = (lng + 180.0) % 360.0
        if (l < 0) l += 360.0
        return l - 180.0
    }
}
