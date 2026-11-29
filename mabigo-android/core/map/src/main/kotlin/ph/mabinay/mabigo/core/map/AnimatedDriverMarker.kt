package ph.mabinay.mabigo.core.map

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import com.google.maps.android.compose.GoogleMapComposable
import com.google.maps.android.compose.Marker
import com.google.maps.android.compose.MarkerState
import ph.mabinay.mabigo.core.model.GeoPoint

/**
 * Driver marker that glides between positions and rotates to [bearing] (null = heading from the
 * movement). Follows [MarkerSmoothing]: the glide lasts as long as the gap between the two fixes
 * (0.4-3 s), and a jump of more than 500 m in under 5 s snaps without animation.
 * [recordedAtMillis] is when the fix was taken (null = now). Filter out fixes with accuracy
 * worse than 100 m before passing them ([MarkerSmoothing.isUsable]).
 */
@Composable
@GoogleMapComposable
fun AnimatedDriverMarker(
    position: GeoPoint,
    bearing: Float?,
    title: String? = null,
    recordedAtMillis: Long? = null,
    @DrawableRes iconRes: Int = R.drawable.map_driver_marker,
    animate: Boolean = true,
    zIndex: Float = 3f,
) {
    val markerState = remember { MarkerState(position.toLatLng()) }
    var rendered by remember { mutableStateOf(position) }
    var lastFix by remember { mutableStateOf<MarkerSmoothing.Fix?>(null) }
    var rotation by remember { mutableFloatStateOf(bearing ?: 0f) }

    LaunchedEffect(position, bearing) {
        val fix = MarkerSmoothing.Fix(position, recordedAtMillis ?: System.currentTimeMillis())
        val move = if (animate) MarkerSmoothing.move(lastFix, fix) else MarkerSmoothing.Move.Snap
        lastFix = fix
        val start = rendered
        val startRotation = rotation
        val distance = MarkerMath.distanceMeters(start, position)
        val targetRotation = bearing
            ?: if (distance > MIN_MOVE_FOR_HEADING_M) MarkerMath.bearingDegrees(start, position) else startRotation

        when (move) {
            MarkerSmoothing.Move.Snap -> {
                rendered = position
                markerState.position = position.toLatLng()
                rotation = targetRotation
            }
            is MarkerSmoothing.Move.Animate -> {
                // Starts from where the marker is drawn now, so a new fix mid-glide never jumps back.
                val progress = Animatable(0f)
                progress.animateTo(1f, tween(move.durationMillis, easing = LinearEasing)) {
                    val p = MarkerMath.lerp(start, position, value)
                    rendered = p
                    markerState.position = p.toLatLng()
                    rotation = MarkerMath.lerpRotation(startRotation, targetRotation, value)
                }
            }
        }
    }

    Marker(
        state = markerState,
        icon = rememberMapIcon(iconRes),
        rotation = rotation,
        flat = true,
        anchor = Offset(0.5f, 0.5f),
        title = title,
        zIndex = zIndex,
    )
}

private const val MIN_MOVE_FOR_HEADING_M = 3.0
