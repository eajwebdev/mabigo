package ph.mabinay.mabigo.core.model

/** LGU settings from `GET /config` (with safe defaults until the first download). */
data class AppConfig(
    val maxPassengers: Map<VehicleType, Int> = mapOf(VehicleType.HabalHabal to 2, VehicleType.Pedicab to 3),
    val offerTimeoutSeconds: Int = 20,
    val noShowWaitMinutes: Int = 5,
    val requirePassengerOtp: Boolean = false,
    val lguHotline: String? = null,
    val emergencyNumber: String = "911",
    val privacyUrl: String? = null,
    val termsUrl: String? = null,
    val serviceArea: ServiceArea? = null,
    /** OAuth client id for "Continue with Google"; null = not offered. */
    val googleClientId: String? = null,
    /** False = the LGU has not set up SMS yet: drivers sign in with Google and type their number. */
    val smsReady: Boolean = true,
    /** Newest APK per app (empty until one is published). */
    val appUpdates: Map<AppVariant, AppUpdateInfo> = emptyMap(),
) {
    fun maxPassengersFor(type: VehicleType): Int = (maxPassengers[type] ?: 1).coerceAtLeast(1)
}

/** Bounding box of the Mabinay service area. */
data class ServiceArea(val south: Double, val west: Double, val north: Double, val east: Double) {
    operator fun contains(p: GeoPoint): Boolean =
        p.latitude in south..north && p.longitude in west..east
}

/** Where the passenger wants to go: a dropped pin, a known place or a whole barangay. */
sealed interface DropOff {
    val point: GeoPoint?
    val label: String

    data class Pin(override val point: GeoPoint, override val label: String) : DropOff
    data class AtPlace(val place: Place) : DropOff {
        override val point: GeoPoint get() = place.point
        override val label: String get() = place.name
    }
    data class AtBarangay(val barangay: Barangay) : DropOff {
        override val point: GeoPoint? get() = barangay.center
        override val label: String get() = barangay.name
    }
}
