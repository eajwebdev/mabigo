package ph.mabinay.mabigo.core.model

import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt

/** Haversine distance in meters (same formula as the API's `Point::distanceTo`). */
fun GeoPoint.distanceMetersTo(other: GeoPoint): Double {
    val dLat = Math.toRadians(other.latitude - latitude)
    val dLng = Math.toRadians(other.longitude - longitude)
    val h = sin(dLat / 2) * sin(dLat / 2) +
        cos(Math.toRadians(latitude)) * cos(Math.toRadians(other.latitude)) * sin(dLng / 2) * sin(dLng / 2)
    return 2 * EARTH_RADIUS_M * atan2(sqrt(h), sqrt(1 - h))
}

private const val EARTH_RADIUS_M = 6_371_008.8

/** One driver position used for the speed average. [speedMps] is the GPS speed when reported. */
data class SpeedSample(val point: GeoPoint, val timeMillis: Long, val speedMps: Double? = null)

/**
 * The driver's positions from the last [windowMs] (60 s), oldest first. Immutable so it can live
 * in UI state; [plus] returns a trimmed copy.
 */
data class SpeedWindow(val samples: List<SpeedSample> = emptyList(), val windowMs: Long = Eta.SPEED_WINDOW_MS) {

    /** Adds a sample (ignored if older than the newest one) and drops samples older than the window. */
    operator fun plus(sample: SpeedSample): SpeedWindow {
        val last = samples.lastOrNull()
        if (last != null && sample.timeMillis < last.timeMillis) return this
        val kept = (samples + sample).filter { sample.timeMillis - it.timeMillis <= windowMs }
        return copy(samples = kept)
    }

    /**
     * Average speed over the window in km/h, or null when unknown. Uses the GPS-reported speeds
     * when there are any (like the API), else distance travelled / time between the samples.
     */
    fun averageKmh(nowMillis: Long): Double? {
        val recent = samples.filter { nowMillis - it.timeMillis <= windowMs }
        val reported = recent.mapNotNull { it.speedMps }
        if (reported.isNotEmpty()) return reported.average() * 3.6
        if (recent.size < 2) return null
        val spanMs = recent.last().timeMillis - recent.first().timeMillis
        if (spanMs < MIN_SPAN_MS) return null
        val meters = recent.zipWithNext { a, b -> a.point.distanceMetersTo(b.point) }.sum()
        return meters / (spanMs / 1000.0) * 3.6
    }

    private companion object {
        const val MIN_SPAN_MS = 5_000L
    }
}

/**
 * ETA (prompt 09 task 4, same rule as the API's EtaCalculator): road distance = straight line x 1.4,
 * speed = the driver's average over the last 60 s, at least 15 km/h (habal-habal) or 8 km/h
 * (pedicab). Shown as "about N min" (at least 1).
 */
object Eta {
    const val ROAD_FACTOR = 1.4
    const val SPEED_WINDOW_MS = 60_000L

    /** A server `eta_minutes` this recent (and not older than our newest position) is preferred. */
    const val SERVER_FRESH_MS = 15_000L

    /** Faster than this is treated as a GPS glitch for the ETA. */
    const val MAX_SPEED_KMH = 80.0

    fun minSpeedKmh(type: VehicleType): Double = when (type) {
        VehicleType.HabalHabal -> 15.0
        VehicleType.Pedicab -> 8.0
    }

    /** Minutes from [from] to [to] at [averageKmh] (null = unknown, the minimum speed is used). */
    fun minutes(from: GeoPoint, to: GeoPoint, averageKmh: Double?, type: VehicleType): Int {
        val km = from.distanceMetersTo(to) / 1000.0 * ROAD_FACTOR
        val kmh = max(averageKmh?.coerceAtMost(MAX_SPEED_KMH) ?: 0.0, minSpeedKmh(type))
        return max(1, ceil(km / kmh * 60).toInt())
    }

    /**
     * Which ETA to show: the server's while it is fresh (fetched within [SERVER_FRESH_MS] and no
     * newer driver position arrived since), else the local estimate; the server's as a last resort.
     */
    fun choose(
        serverMinutes: Int?,
        serverAtMillis: Long?,
        newerPositionSinceServer: Boolean,
        localMinutes: Int?,
        nowMillis: Long,
    ): Int? {
        val fresh = serverMinutes != null && serverAtMillis != null &&
            nowMillis - serverAtMillis <= SERVER_FRESH_MS && !newerPositionSinceServer
        return if (fresh) serverMinutes else localMinutes ?: serverMinutes
    }
}
