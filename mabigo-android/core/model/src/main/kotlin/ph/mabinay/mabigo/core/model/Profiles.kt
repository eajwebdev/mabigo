package ph.mabinay.mabigo.core.model

import kotlinx.serialization.Serializable

/** Passenger details asked once on first launch (no account). */
data class GuestProfile(
    val name: String,
    val mobile: String,
    val privacyAccepted: Boolean,
)

/** Local app preferences (DataStore). */
data class AppSettings(
    val onboardingComplete: Boolean = false,
    val batteryGuideShown: Boolean = false,
    val keepScreenOnDuringTrip: Boolean = true,
)

@Serializable
data class Barangay(
    val id: Long,
    val name: String,
    val center: GeoPoint? = null,
)

@Serializable
data class Place(
    val id: Long,
    val name: String,
    val barangayId: Long? = null,
    val category: String? = null,
    val point: GeoPoint,
    val barangayName: String? = null,
)
