package ph.mabinay.mabigo.core.map

import ph.mabinay.mabigo.core.model.GeoPoint

/**
 * Marker smoothing rules (prompt 09 task 3), pure so they are unit tested:
 * - points with accuracy worse than 100 m are ignored;
 * - a jump of more than 500 m in less than 5 s is a GPS glitch / teleport: snap, no animation;
 * - otherwise glide from the old to the new point over the time between the two fixes
 *   (clamped), so the marker keeps moving between 4 s updates instead of hopping.
 */
object MarkerSmoothing {
    const val MAX_ACCURACY_M = 100.0
    const val SNAP_JUMP_M = 500.0
    const val SNAP_WINDOW_MS = 5_000L
    const val MIN_ANIMATION_MS = 400L
    const val MAX_ANIMATION_MS = 3_000L

    /** One position as shown on the map, with the time it was recorded (ms). */
    data class Fix(val point: GeoPoint, val timeMillis: Long)

    sealed interface Move {
        data object Snap : Move
        data class Animate(val durationMillis: Int) : Move
    }

    /** False for fixes too inaccurate to show (accuracy unknown = usable). */
    fun isUsable(accuracyMeters: Double?): Boolean = accuracyMeters == null || accuracyMeters <= MAX_ACCURACY_M

    fun move(from: Fix?, to: Fix): Move {
        if (from == null) return Move.Snap
        val dt = (to.timeMillis - from.timeMillis).coerceAtLeast(0)
        val distance = MarkerMath.distanceMeters(from.point, to.point)
        if (distance > SNAP_JUMP_M && dt < SNAP_WINDOW_MS) return Move.Snap
        return Move.Animate(dt.coerceIn(MIN_ANIMATION_MS, MAX_ANIMATION_MS).toInt())
    }
}
