package ph.mabinay.mabigo.core.network.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import ph.mabinay.mabigo.core.model.AppConfig
import ph.mabinay.mabigo.core.model.AppUpdateInfo
import ph.mabinay.mabigo.core.model.AppVariant
import ph.mabinay.mabigo.core.model.Barangay
import ph.mabinay.mabigo.core.model.GeoPoint
import ph.mabinay.mabigo.core.model.Place
import ph.mabinay.mabigo.core.model.RideStatus
import ph.mabinay.mabigo.core.model.ServiceArea
import ph.mabinay.mabigo.core.model.VehicleType

// Wire formats of mabigo-api (app/Http/Resources, LookupController, Events). Field names = API keys.

/** Laravel JsonResource wrapper: `{ "data": ... }`. */
@Serializable
data class DataEnvelope<T>(val data: T)

@Serializable
data class MessageResponse(val message: String? = null)

// ------------------------------------------------------------------ Guest

@Serializable
data class GuestSessionRequest(
    @SerialName("device_uuid") val deviceUuid: String,
    val name: String,
    val phone: String,
    @SerialName("otp_code") val otpCode: String? = null,
    @SerialName("google_id_token") val googleIdToken: String? = null,
)

@Serializable
data class GoogleTokenRequest(@SerialName("google_id_token") val googleIdToken: String)

/** What the welcome form can be filled with: this Google account's name and last used number. */
@Serializable
data class GoogleProfileDto(val name: String? = null, val email: String, val phone: String? = null)

@Serializable
data class GuestSessionResponse(val token: String, val guest: GuestDto)

@Serializable
data class GuestDto(
    val id: Long,
    @SerialName("device_uuid") val deviceUuid: String? = null,
    val name: String,
    val phone: String,
    @SerialName("phone_verified") val phoneVerified: Boolean = false,
)

@Serializable
data class PhoneRequest(val phone: String)

@Serializable
data class OtpRequestResponse(
    val message: String? = null,
    @SerialName("expires_in") val expiresIn: Int? = null,
    @SerialName("debug_code") val debugCode: String? = null,
)

@Serializable
data class GuestProfileRequest(
    val name: String? = null,
    val phone: String? = null,
    @SerialName("otp_code") val otpCode: String? = null,
)

@Serializable
data class FcmTokenRequest(val token: String)

// ----------------------------------------------------------------- Lookups

@Serializable
data class ConfigDto(
    @SerialName("max_passengers") val maxPassengers: Map<String, Int> = emptyMap(),
    @SerialName("offer_timeout_seconds") val offerTimeoutSeconds: Int? = null,
    @SerialName("no_show_wait_minutes") val noShowWaitMinutes: Int? = null,
    @SerialName("require_passenger_otp") val requirePassengerOtp: Boolean = false,
    @SerialName("lgu_hotline") val lguHotline: String? = null,
    @SerialName("emergency_number") val emergencyNumber: String? = null,
    @SerialName("service_area") val serviceArea: ServiceAreaDto? = null,
    @SerialName("privacy_url") val privacyUrl: String? = null,
    @SerialName("terms_url") val termsUrl: String? = null,
    @SerialName("eaj_facebook_url") val eajFacebookUrl: String? = null,
    @SerialName("google_client_id") val googleClientId: String? = null,
    @SerialName("sms_ready") val smsReady: Boolean = true,
    @SerialName("app_versions") val appVersions: Map<String, AppVersionDto?> = emptyMap(),
) {
    fun toModel(): AppConfig {
        val defaults = AppConfig()
        return AppConfig(
            maxPassengers = VehicleType.entries.associateWith { type ->
                maxPassengers[type.wireName()] ?: defaults.maxPassengersFor(type)
            },
            offerTimeoutSeconds = offerTimeoutSeconds ?: defaults.offerTimeoutSeconds,
            noShowWaitMinutes = noShowWaitMinutes ?: defaults.noShowWaitMinutes,
            requirePassengerOtp = requirePassengerOtp,
            lguHotline = lguHotline?.takeIf { it.isNotBlank() },
            emergencyNumber = emergencyNumber ?: defaults.emergencyNumber,
            privacyUrl = privacyUrl,
            googleClientId = googleClientId?.takeIf { it.isNotBlank() },
            smsReady = smsReady,
            appUpdates = AppVariant.entries.mapNotNull { app -> appVersions[app.wireName]?.toModel()?.let { app to it } }.toMap(),
            termsUrl = termsUrl,
            serviceArea = serviceArea?.let { ServiceArea(it.south, it.west, it.north, it.east) },
        )
    }
}

@Serializable
data class AppVersionDto(
    @SerialName("latest_version_code") val latestVersionCode: Int,
    @SerialName("latest_version_name") val latestVersionName: String,
    @SerialName("min_version_code") val minVersionCode: Int = 0,
    @SerialName("download_url") val downloadUrl: String,
    val notes: String? = null,
) {
    fun toModel() = AppUpdateInfo(latestVersionCode, latestVersionName, minVersionCode, downloadUrl, notes?.takeIf { it.isNotBlank() })
}

@Serializable
data class ServiceAreaDto(
    @Serializable(FlexibleDouble::class) val south: Double,
    @Serializable(FlexibleDouble::class) val west: Double,
    @Serializable(FlexibleDouble::class) val north: Double,
    @Serializable(FlexibleDouble::class) val east: Double,
)

fun VehicleType.wireName(): String = when (this) {
    VehicleType.HabalHabal -> "habal_habal"
    VehicleType.Pedicab -> "pedicab"
}

@Serializable
data class BarangayDto(
    val id: Long,
    val name: String,
    @Serializable(FlexibleDouble::class) val lat: Double? = null,
    @Serializable(FlexibleDouble::class) val lng: Double? = null,
) {
    fun toModel() = Barangay(id, name, if (lat != null && lng != null) GeoPoint(lat, lng) else null)
}

@Serializable
data class PlaceDto(
    val id: Long,
    val name: String,
    @SerialName("barangay_id") val barangayId: Long? = null,
    val barangay: String? = null,
    @Serializable(FlexibleDouble::class) val lat: Double,
    @Serializable(FlexibleDouble::class) val lng: Double,
) {
    fun toModel() = Place(id, name, barangayId, category = null, point = GeoPoint(lat, lng), barangayName = barangay)
}

@Serializable
data class FareEstimateDto(
    @SerialName("distance_km") @Serializable(FlexibleDouble::class) val distanceKm: Double? = null,
    @Serializable(FlexibleDouble::class) val fare: Double? = null,
    @SerialName("fare_low") @Serializable(FlexibleDouble::class) val fareLow: Double? = null,
    @SerialName("fare_high") @Serializable(FlexibleDouble::class) val fareHigh: Double? = null,
    val currency: String? = null,
)

@Serializable
data class NearbyDriversDto(
    val count: Int = 0,
    @SerialName("radius_km") @Serializable(FlexibleDouble::class) val radiusKm: Double? = null,
    val drivers: List<NearbyDriverDto> = emptyList(),
)

@Serializable
data class NearbyDriverDto(
    @Serializable(FlexibleDouble::class) val lat: Double,
    @Serializable(FlexibleDouble::class) val lng: Double,
    @SerialName("vehicle_type") val vehicleType: VehicleType? = null,
)

// ------------------------------------------------------------------- Rides

@Serializable
data class BookRideRequest(
    @SerialName("vehicle_type") val vehicleType: VehicleType,
    @SerialName("pickup_lat") val pickupLat: Double,
    @SerialName("pickup_lng") val pickupLng: Double,
    @SerialName("pickup_address") val pickupAddress: String? = null,
    @SerialName("pickup_details") val pickupDetails: String? = null,
    @SerialName("dropoff_lat") val dropoffLat: Double? = null,
    @SerialName("dropoff_lng") val dropoffLng: Double? = null,
    @SerialName("dropoff_place_id") val dropoffPlaceId: Long? = null,
    @SerialName("dropoff_barangay_id") val dropoffBarangayId: Long? = null,
    @SerialName("dropoff_details") val dropoffDetails: String? = null,
    @SerialName("passenger_count") val passengerCount: Int,
    val note: String? = null,
)

@Serializable
data class BookRideResponse(val data: RideDto, val meta: BookRideMeta? = null)

@Serializable
data class BookRideMeta(@SerialName("drivers_offered") val driversOffered: Int = 0)

@Serializable
data class RidePage(val data: List<RideDto> = emptyList(), val meta: PageMeta? = null)

@Serializable
data class PageMeta(
    @SerialName("current_page") val currentPage: Int = 1,
    @SerialName("last_page") val lastPage: Int = 1,
)

/** `app/Http/Resources/RideResource.php` */
@Serializable
data class RideDto(
    val id: Long,
    val code: String? = null,
    val status: RideStatus,
    @SerialName("status_label") val statusLabel: String? = null,
    @SerialName("vehicle_type") val vehicleType: VehicleType = VehicleType.HabalHabal,
    @SerialName("passenger_count") val passengerCount: Int = 1,
    val note: String? = null,
    val pickup: RidePointDto,
    val dropoff: RidePointDto,
    @SerialName("est_distance_km") @Serializable(FlexibleDouble::class) val estDistanceKm: Double? = null,
    @SerialName("fare_estimate") @Serializable(FlexibleDouble::class) val fareEstimate: Double? = null,
    @SerialName("share_url") val shareUrl: String? = null,
    val driver: DriverCardDto? = null,
    @SerialName("driver_location") val driverLocation: DriverLocationDto? = null,
    @SerialName("eta_minutes") @Serializable(FlexibleInt::class) val etaMinutes: Int? = null,
    val rating: RatingDto? = null,
    @SerialName("can_rate") val canRate: Boolean = false,
    @SerialName("cancelled_by") val cancelledBy: String? = null,
    @SerialName("cancel_reason") val cancelReason: String? = null,
    @SerialName("created_at") val createdAt: String? = null,
    @SerialName("accepted_at") val acceptedAt: String? = null,
    @SerialName("arrived_at") val arrivedAt: String? = null,
    @SerialName("started_at") val startedAt: String? = null,
    @SerialName("completed_at") val completedAt: String? = null,
    @SerialName("cancelled_at") val cancelledAt: String? = null,
    @SerialName("no_show_allowed_at") val noShowAllowedAt: String? = null,
    val passenger: PassengerDto? = null,
)

@Serializable
data class RidePointDto(
    @Serializable(FlexibleDouble::class) val lat: Double,
    @Serializable(FlexibleDouble::class) val lng: Double,
    val address: String? = null,
    val details: String? = null,
    @SerialName("place_id") val placeId: Long? = null,
    @SerialName("barangay_id") val barangayId: Long? = null,
    val label: String? = null,
) {
    val point: GeoPoint get() = GeoPoint(lat, lng)
}

/** `DriverCardResource`: photo, name, plate, vehicle, "LGU Verified", rating, phone. */
@Serializable
data class DriverCardDto(
    val id: Long,
    val name: String? = null,
    @SerialName("photo_url") val photoUrl: String? = null,
    val phone: String? = null,
    @SerialName("vehicle_type") val vehicleType: VehicleType? = null,
    val plate: String? = null,
    @SerialName("vehicle_make") val vehicleMake: String? = null,
    @SerialName("vehicle_color") val vehicleColor: String? = null,
    @SerialName("rating_avg") @Serializable(FlexibleDouble::class) val ratingAvg: Double? = null,
    @SerialName("rating_count") val ratingCount: Int = 0,
    @SerialName("lgu_verified") val lguVerified: Boolean = false,
)

@Serializable
data class DriverLocationDto(
    @Serializable(FlexibleDouble::class) val lat: Double,
    @Serializable(FlexibleDouble::class) val lng: Double,
    @Serializable(FlexibleDouble::class) val accuracy: Double? = null,
    @SerialName("recorded_at") val recordedAt: String? = null,
    @SerialName("age_seconds") @Serializable(FlexibleInt::class) val ageSeconds: Int? = null,
)

@Serializable
data class RatingDto(val score: Int, val comment: String? = null)

@Serializable
data class PassengerDto(
    val name: String? = null,
    val phone: String? = null,
    @SerialName("phone_display") val phoneDisplay: String? = null,
)

@Serializable
data class CancelRideRequest(val reason: String? = null)

@Serializable
data class RateRideRequest(val score: Int, val comment: String? = null)

@Serializable
data class SosRequest(val lat: Double, val lng: Double)

@Serializable
data class SosResponse(
    @SerialName("sos_id") val sosId: Long? = null,
    val message: String? = null,
    @SerialName("lgu_hotline") val lguHotline: String? = null,
    @SerialName("emergency_number") val emergencyNumber: String? = null,
)

// ------------------------------------------------- Realtime (private-ride.{id})

/** Event `RideStatusChanged` (app/Events/RideStatusChanged.php). */
@Serializable
data class RideStatusChangedPayload(
    @SerialName("ride_id") val rideId: Long,
    val code: String? = null,
    val status: RideStatus,
    @SerialName("status_label") val statusLabel: String? = null,
    @SerialName("cancelled_by") val cancelledBy: String? = null,
    @SerialName("cancel_reason") val cancelReason: String? = null,
    val driver: DriverCardDto? = null,
    val at: String? = null,
)

/** Event `DriverLocationUpdated` on the ride channel (LocationIngestService::storeBreadcrumb). */
@Serializable
data class DriverLocationPayload(
    @SerialName("ride_id") val rideId: Long? = null,
    @SerialName("driver_id") val driverId: Long? = null,
    @Serializable(FlexibleDouble::class) val lat: Double,
    @Serializable(FlexibleDouble::class) val lng: Double,
    @Serializable(FlexibleDouble::class) val accuracy: Double? = null,
    @Serializable(FlexibleDouble::class) val speed: Double? = null,
    @Serializable(FlexibleDouble::class) val bearing: Double? = null,
    @SerialName("recorded_at") val recordedAt: String? = null,
)

object RideEvents {
    const val STATUS_CHANGED = "RideStatusChanged"
    const val DRIVER_LOCATION = "DriverLocationUpdated"
}
