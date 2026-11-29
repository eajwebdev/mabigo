package ph.mabinay.mabigo.core.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** WGS84 point (SRID 4326), same as the API's `lat` / `lng` fields. */
@Serializable
data class GeoPoint(
    @SerialName("lat") val latitude: Double,
    @SerialName("lng") val longitude: Double,
) {
    init {
        require(latitude in -90.0..90.0) { "latitude out of range: $latitude" }
        require(longitude in -180.0..180.0) { "longitude out of range: $longitude" }
    }

    companion object {
        /** Approximate centre of Mabinay, Negros Oriental (poblacion). Used before the first GPS fix. */
        val MABINAY_CENTER = GeoPoint(9.7296, 122.9237)
    }
}

/** One location reading from the device (Fused provider). */
data class LocationFix(
    val point: GeoPoint,
    val accuracyMeters: Float?,
    val bearingDegrees: Float?,
    val speedMetersPerSecond: Float?,
    val timeMillis: Long,
)
