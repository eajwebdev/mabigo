package ph.mabinay.mabigo.driver.tracking

import ph.mabinay.mabigo.core.model.LocationFix
import ph.mabinay.mabigo.core.map.MarkerMath

/** Which GPS fixes of a trip are worth sending: after moving, or after a while of standing still. */
internal object StillFilter {
    const val STILL_REPORT_MS = 12_000L

    fun shouldSend(previous: LocationFix?, fix: LocationFix, minDistanceM: Float): Boolean =
        previous == null ||
            fix.timeMillis - previous.timeMillis >= STILL_REPORT_MS ||
            MarkerMath.distanceMeters(previous.point, fix.point) >= minDistanceM
}
