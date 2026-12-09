package ph.mabinay.mabigo.driver.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import okhttp3.MultipartBody
import okhttp3.RequestBody
import ph.mabinay.mabigo.core.model.DriverStatus
import ph.mabinay.mabigo.core.model.VehicleType
import ph.mabinay.mabigo.core.network.model.CancelRideRequest
import ph.mabinay.mabigo.core.network.model.DataEnvelope
import ph.mabinay.mabigo.core.network.model.FcmTokenRequest
import ph.mabinay.mabigo.core.network.model.FlexibleDouble
import ph.mabinay.mabigo.core.network.model.FlexibleInt
import ph.mabinay.mabigo.core.network.model.MessageResponse
import ph.mabinay.mabigo.core.network.model.OtpRequestResponse
import ph.mabinay.mabigo.core.network.model.PhoneRequest
import ph.mabinay.mabigo.core.network.model.RideDto
import ph.mabinay.mabigo.core.network.model.RidePage
import ph.mabinay.mabigo.core.network.model.RidePointDto
import ph.mabinay.mabigo.core.network.model.SosRequest
import ph.mabinay.mabigo.core.network.model.SosResponse
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Headers
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Part
import retrofit2.http.Path
import retrofit2.http.Query

/** Driver endpoints of `/api/v1` (contract: mabigo-api/docs/api/README.md). */
interface DriverApi {
    @Headers("No-Auth: true")
    @POST("driver/otp/request")
    suspend fun requestOtp(@Body body: PhoneRequest): OtpRequestResponse

    @Headers("No-Auth: true")
    @POST("driver/otp/verify")
    suspend fun verifyOtp(@Body body: OtpVerifyRequest): OtpVerifyResponse

    @Headers("No-Auth: true")
    @POST("driver/google")
    suspend fun google(@Body body: DriverGoogleRequest): DriverGoogleResponse

    @GET("driver/me")
    suspend fun me(): DataEnvelope<DriverSelfDto>

    /** Any subset of profile fields (resumable wizard). */
    @POST("driver/profile")
    suspend fun updateProfile(@Body fields: JsonObject): DataEnvelope<DriverSelfDto>

    @Multipart
    @POST("driver/documents")
    suspend fun uploadDocument(@Part("type") type: RequestBody, @Part file: MultipartBody.Part): UploadResponse

    @POST("driver/submit")
    suspend fun submit(): DataEnvelope<DriverSelfDto>

    @PUT("driver/fcm-token")
    suspend fun fcmToken(@Body body: FcmTokenRequest): MessageResponse

    @POST("driver/online")
    suspend fun online(@Body body: OnlineRequest): AvailabilityResponse

    @POST("driver/offline")
    suspend fun offline(): AvailabilityResponse

    @POST("driver/logout")
    suspend fun logout(): MessageResponse

    @POST("driver/location")
    suspend fun location(@Body body: LocationBatchRequest): LocationBatchResponse

    @GET("driver/offers/current")
    suspend fun currentOffer(): DataEnvelope<OfferDto?>

    @GET("driver/rides/active")
    suspend fun activeRide(): DataEnvelope<RideDto?>

    @GET("driver/rides")
    suspend fun rides(@Query("page") page: Int = 1): RidePage

    @GET("driver/stats")
    suspend fun stats(): StatsDto

    @POST("rides/{id}/accept") suspend fun accept(@Path("id") id: Long): DataEnvelope<RideDto>
    @POST("rides/{id}/decline") suspend fun decline(@Path("id") id: Long): MessageResponse
    @POST("rides/{id}/arrived") suspend fun arrived(@Path("id") id: Long): DataEnvelope<RideDto>
    @POST("rides/{id}/start") suspend fun start(@Path("id") id: Long): DataEnvelope<RideDto>
    @POST("rides/{id}/complete") suspend fun complete(@Path("id") id: Long): DataEnvelope<RideDto>
    @POST("rides/{id}/no-show") suspend fun noShow(@Path("id") id: Long): DataEnvelope<RideDto>
    @POST("rides/{id}/cancel") suspend fun cancel(@Path("id") id: Long, @Body body: CancelRideRequest): DataEnvelope<RideDto>
    @POST("rides/{id}/sos") suspend fun sos(@Path("id") id: Long, @Body body: SosRequest): SosResponse
    @GET("rides/{id}") suspend fun ride(@Path("id") id: Long): DataEnvelope<RideDto>
}

@Serializable
data class OtpVerifyRequest(
    val phone: String,
    val code: String,
    @SerialName("device_name") val deviceName: String,
    @SerialName("google_id_token") val googleIdToken: String? = null,
)

@Serializable
data class DriverGoogleRequest(
    @SerialName("google_id_token") val googleIdToken: String,
    @SerialName("device_name") val deviceName: String,
    /** Only when SMS is not set up: the number typed by the new driver. */
    val phone: String? = null,
)

/**
 * [linked] false = no driver uses this Google account yet: the phone must be verified by SMS first,
 * or, when [phoneRequired] (no SMS set up), sent again with the typed phone number.
 */
@Serializable
data class DriverGoogleResponse(
    val linked: Boolean,
    @SerialName("phone_required") val phoneRequired: Boolean = false,
    val name: String? = null,
    val email: String? = null,
    val token: String? = null,
    val driver: DriverSelfDto? = null,
)

@Serializable
data class OtpVerifyResponse(val token: String, @SerialName("is_new") val isNew: Boolean = false, val driver: DriverSelfDto)

/** `app/Http/Resources/DriverSelfResource.php` */
@Serializable
data class DriverSelfDto(
    val id: Long,
    val phone: String? = null,
    val status: DriverStatus,
    @SerialName("status_label") val statusLabel: String? = null,
    @SerialName("status_reason") val statusReason: String? = null,
    @SerialName("can_go_online") val canGoOnline: Boolean = false,
    @SerialName("is_online") val isOnline: Boolean = false,
    @SerialName("on_ride") val onRide: Boolean = false,
    @SerialName("submitted_at") val submittedAt: String? = null,
    @SerialName("approved_at") val approvedAt: String? = null,
    val profile: ProfileDto = ProfileDto(),
    val vehicle: VehicleDto = VehicleDto(),
    val license: LicenseDto = LicenseDto(),
    @SerialName("lgu_permit_no") val lguPermitNo: String? = null,
    @SerialName("photo_url") val photoUrl: String? = null,
    @SerialName("rating_avg") @Serializable(FlexibleDouble::class) val ratingAvg: Double? = null,
    @SerialName("rating_count") val ratingCount: Int = 0,
    val documents: List<DocumentDto> = emptyList(),
    @SerialName("required_documents") val requiredDocuments: List<String> = emptyList(),
    @SerialName("missing_documents") val missingDocuments: List<String> = emptyList(),
    @SerialName("rejected_documents") val rejectedDocuments: List<String> = emptyList(),
    val settings: DriverSettingsDto = DriverSettingsDto(),
) {
    fun document(type: String): DocumentDto? = documents.firstOrNull { it.type == type }
}

@Serializable
data class ProfileDto(
    @SerialName("full_name") val fullName: String? = null,
    val birthdate: String? = null,
    @SerialName("barangay_id") val barangayId: Long? = null,
    val barangay: String? = null,
    val address: String? = null,
    @SerialName("emergency_contact_name") val emergencyContactName: String? = null,
    @SerialName("emergency_contact_phone") val emergencyContactPhone: String? = null,
    @SerialName("consent_tracking") val consentTracking: Boolean = false,
    @SerialName("consent_privacy") val consentPrivacy: Boolean = false,
)

@Serializable
data class VehicleDto(
    val type: VehicleType? = null,
    @SerialName("plate_no") val plateNo: String? = null,
    @SerialName("body_no") val bodyNo: String? = null,
    val make: String? = null,
    val color: String? = null,
)

@Serializable
data class LicenseDto(
    @SerialName("license_no") val licenseNo: String? = null,
    @SerialName("expires_at") val expiresAt: String? = null,
    @SerialName("restriction_codes") val restrictionCodes: String? = null,
    @SerialName("days_until_expiry") val daysUntilExpiry: Int? = null,
    val expired: Boolean = false,
)

@Serializable
data class DocumentDto(
    val type: String,
    val label: String? = null,
    val status: String = "pending",
    @SerialName("reject_reason") val rejectReason: String? = null,
    @SerialName("uploaded_at") val uploadedAt: String? = null,
)

@Serializable
data class DriverSettingsDto(@SerialName("require_lgu_permit") val requireLguPermit: Boolean = false)

@Serializable
data class UploadResponse(val document: DocumentDto, @SerialName("missing_documents") val missingDocuments: List<String> = emptyList())

@Serializable
data class OnlineRequest(val lat: Double? = null, val lng: Double? = null, val accuracy: Double? = null)

@Serializable
data class AvailabilityResponse(@SerialName("is_online") val isOnline: Boolean, @SerialName("on_ride") val onRide: Boolean = false)

@Serializable
data class LocationPointDto(
    val lat: Double,
    val lng: Double,
    val accuracy: Double? = null,
    val speed: Double? = null,
    val bearing: Double? = null,
    /** Epoch milliseconds (accepted by the API). */
    @SerialName("recorded_at") val recordedAt: Long,
)

@Serializable
data class LocationBatchRequest(val points: List<LocationPointDto>, @SerialName("sent_at") val sentAt: Long)

@Serializable
data class LocationBatchResponse(
    val received: Int = 0,
    val stored: Int = 0,
    val rejected: Int = 0,
    val duplicates: Int = 0,
    @SerialName("is_online") val isOnline: Boolean = true,
    @SerialName("on_ride") val onRide: Boolean = false,
    @SerialName("active_ride_id") val activeRideId: Long? = null,
    val tracking: TrackingDto? = null,
)

@Serializable
data class TrackingDto(
    @SerialName("interval_seconds") @Serializable(FlexibleInt::class) val intervalSeconds: Int,
    @SerialName("min_distance_m") @Serializable(FlexibleInt::class) val minDistanceM: Int,
)

/** `RideDispatcher::offerPayload()` (event RideOffered and GET /driver/offers/current). */
@Serializable
data class OfferDto(
    @SerialName("ride_id") val rideId: Long,
    val code: String? = null,
    @SerialName("vehicle_type") val vehicleType: VehicleType? = null,
    val pickup: RidePointDto,
    val dropoff: RidePointDto,
    @SerialName("passenger_count") val passengerCount: Int = 1,
    val note: String? = null,
    @SerialName("distance_to_pickup_km") @Serializable(FlexibleDouble::class) val distanceToPickupKm: Double? = null,
    @SerialName("est_distance_km") @Serializable(FlexibleDouble::class) val estDistanceKm: Double? = null,
    @SerialName("fare_estimate") @Serializable(FlexibleDouble::class) val fareEstimate: Double? = null,
    @SerialName("offered_at") val offeredAt: String? = null,
    @SerialName("expires_at") val expiresAt: String? = null,
    @SerialName("timeout_seconds") val timeoutSeconds: Int = 20,
)

@Serializable
data class StatsDto(
    @SerialName("trips_today") val tripsToday: Int = 0,
    @SerialName("fares_today") @Serializable(FlexibleDouble::class) val faresToday: Double = 0.0,
    @SerialName("trips_total") val tripsTotal: Int = 0,
    @SerialName("rating_avg") @Serializable(FlexibleDouble::class) val ratingAvg: Double = 0.0,
    @SerialName("rating_count") val ratingCount: Int = 0,
    @SerialName("license_expires_at") val licenseExpiresAt: String? = null,
    @SerialName("license_days_left") val licenseDaysLeft: Int? = null,
)

// Realtime payloads on private-driver.{id}
@Serializable data class RideClosedPayload(@SerialName("ride_id") val rideId: Long, val reason: String? = null)
@Serializable data class DriverStatusPayload(val status: DriverStatus, val reason: String? = null, val from: String? = null)
@Serializable data class WentOfflinePayload(val reason: String? = null)
