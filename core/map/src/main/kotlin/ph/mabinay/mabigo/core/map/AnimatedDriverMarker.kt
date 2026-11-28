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
 * Driver marker that glides to each new position over [durationMillis] (~1 s, matching the
 * driver's on-trip update rate) and rotates to [bearing]. When [bearing] is null the heading is
 * computed from the movement. Jumps larger than [snapDistanceMeters] are applied instantly.
 */
@Composable
@GoogleMapComposable
fun AnimatedDriverMarker(
    position: GeoPoint,
    bearing: Float?,
    title: String? = null,
    @DrawableRes iconRes: Int = R.drawable.map_driver_marker,
    durationMillis: Int = 1_000,
    snapDistanceMeters: Double = 2_000.0,
    zIndex: Float = 3f,
) {
    val markerState = remember { MarkerState(position.toLatLng()) }
    var rendered by remember { mutableStateOf(position) }
    var rotation by remember { mutableFloatStateOf(bearing ?: 0f) }

    LaunchedEffect(position, bearing) {
        val start = rendered
        val startRotation = rotation
        val distance = MarkerMath.distanceMeters(start, position)
        val targetRotation = bearing
            ?: if (distance > MIN_MOVE_FOR_HEADING_M) MarkerMath.bearingDegrees(start, position) else startRotation

        if (distance > snapDistanceMeters || durationMillis <= 0) {
            rendered = position
            markerState.position = position.toLatLng()
            rotation = targetRotation
            return@LaunchedEffect
        }
        val progress = Animatable(0f)
        progress.animateTo(1f, tween(durationMillis, easing = LinearEasing)) {
            val p = MarkerMath.lerp(start, position, value)
            rendered = p
            markerState.position = p.toLatLng()
            rotation = MarkerMath.lerpRotation(startRotation, targetRotation, value)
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
