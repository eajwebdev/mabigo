package ph.mabinay.mabigo.core.map

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import ph.mabinay.mabigo.core.model.GeoPoint

/** Where a gliding marker is drawn right now. */
@Stable
class MarkerMotion internal constructor(position: GeoPoint, rotation: Float) {
    var position by mutableStateOf(position)
        internal set
    var rotation by mutableFloatStateOf(rotation)
        internal set
}

/**
 * Glides between positions and rotates to [bearing] (null = heading from the movement).
 * Follows [MarkerSmoothing]: the glide lasts as long as the gap between the two fixes
 * (0.4-3 s), and a jump of more than 500 m in under 5 s snaps without animation.
 * [recordedAtMillis] is when the fix was taken (null = now). Filter out fixes with accuracy
 * worse than 100 m before passing them ([MarkerSmoothing.isUsable]).
 */
@Composable
fun rememberMarkerMotion(position: GeoPoint, bearing: Float?, recordedAtMillis: Long? = null): MarkerMotion {
    val motion = remember { MarkerMotion(position, bearing ?: 0f) }
    var lastFix by remember { mutableStateOf<MarkerSmoothing.Fix?>(null) }

    LaunchedEffect(position, bearing) {
        val fix = MarkerSmoothing.Fix(position, recordedAtMillis ?: System.currentTimeMillis())
        val move = MarkerSmoothing.move(lastFix, fix)
        lastFix = fix
        val start = motion.position
        val startRotation = motion.rotation
        val distance = MarkerMath.distanceMeters(start, position)
        val targetRotation = bearing
            ?: if (distance > MIN_MOVE_FOR_HEADING_M) MarkerMath.bearingDegrees(start, position) else startRotation

        when (move) {
            MarkerSmoothing.Move.Snap -> {
                motion.position = position
                motion.rotation = targetRotation
            }
            is MarkerSmoothing.Move.Animate -> {
                // Starts from where the marker is drawn now, so a new fix mid-glide never jumps back.
                Animatable(0f).animateTo(1f, tween(move.durationMillis, easing = LinearEasing)) {
                    motion.position = MarkerMath.lerp(start, position, value)
                    motion.rotation = MarkerMath.lerpRotation(startRotation, targetRotation, value)
                }
            }
        }
    }
    return motion
}

private const val MIN_MOVE_FOR_HEADING_M = 3.0
