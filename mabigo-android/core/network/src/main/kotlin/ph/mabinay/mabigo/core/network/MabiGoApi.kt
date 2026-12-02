package ph.mabinay.mabigo.core.network

import kotlinx.serialization.Serializable
import ph.mabinay.mabigo.core.network.model.BarangayDto
import ph.mabinay.mabigo.core.network.model.BookRideRequest
import ph.mabinay.mabigo.core.network.model.BookRideResponse
import ph.mabinay.mabigo.core.network.model.CancelRideRequest
import ph.mabinay.mabigo.core.network.model.ConfigDto
import ph.mabinay.mabigo.core.network.model.DataEnvelope
import ph.mabinay.mabigo.core.network.model.FareEstimateDto
import ph.mabinay.mabigo.core.network.model.FcmTokenRequest
import ph.mabinay.mabigo.core.network.model.GoogleProfileDto
import ph.mabinay.mabigo.core.network.model.GoogleTokenRequest
import ph.mabinay.mabigo.core.network.model.GuestDto
import ph.mabinay.mabigo.core.network.model.GuestProfileRequest
import ph.mabinay.mabigo.core.network.model.GuestSessionRequest
import ph.mabinay.mabigo.core.network.model.GuestSessionResponse
import ph.mabinay.mabigo.core.network.model.MessageResponse
import ph.mabinay.mabigo.core.network.model.NearbyDriversDto
import ph.mabinay.mabigo.core.network.model.OtpRequestResponse
import ph.mabinay.mabigo.core.network.model.PhoneRequest
import ph.mabinay.mabigo.core.network.model.PlaceDto
import ph.mabinay.mabigo.core.network.model.RateRideRequest
import ph.mabinay.mabigo.core.network.model.RideDto
import ph.mabinay.mabigo.core.network.model.RidePage
import ph.mabinay.mabigo.core.network.model.SosRequest
import ph.mabinay.mabigo.core.network.model.SosResponse
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Headers
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query

/**
 * Retrofit interface for `/api/v1` (contract: mabigo-api/docs/api/README.md).
 * Driver-only endpoints are added in the driver phase.
 */
interface MabiGoApi {
    /** `GET /api/v1/health` -> `{"status":"ok","time":"ISO8601"}` */
    @GET("health")
    suspend fun health(): HealthResponse

    @GET("config")
    suspend fun config(): ConfigDto

    // ---- Guest (passenger) ----

    @Headers("No-Auth: true")
    @POST("guest/session")
    suspend fun guestSession(@Body body: GuestSessionRequest): GuestSessionResponse

    @Headers("No-Auth: true")
    @POST("guest/google")
    suspend fun guestGoogle(@Body body: GoogleTokenRequest): GoogleProfileDto

    @Headers("No-Auth: true")
    @POST("guest/otp/request")
    suspend fun guestOtpRequest(@Body body: PhoneRequest): OtpRequestResponse

    @GET("guest/me")
    suspend fun guestMe(): DataEnvelope<GuestDto>

    @PUT("guest/profile")
    suspend fun guestProfile(@Body body: GuestProfileRequest): DataEnvelope<GuestDto>

    @PUT("guest/fcm-token")
    suspend fun guestFcmToken(@Body body: FcmTokenRequest): MessageResponse

    // ---- Lookups (guest or driver token) ----

    @GET("barangays")
    suspend fun barangays(): DataEnvelope<List<BarangayDto>>

    @GET("places")
    suspend fun places(): DataEnvelope<List<PlaceDto>>

    /** `type` = habal_habal | pedicab, `from`/`to` = "lat,lng". */
    @GET("fare/estimate")
    suspend fun fareEstimate(@Query("type") type: String, @Query("from") from: String, @Query("to") to: String): FareEstimateDto

    @GET("drivers/nearby")
    suspend fun nearbyDrivers(@Query("lat") lat: Double, @Query("lng") lng: Double, @Query("type") type: String?): NearbyDriversDto

    // ---- Rides ----

    @POST("rides")
    suspend fun bookRide(@Body body: BookRideRequest): BookRideResponse

    @GET("rides")
    suspend fun rides(@Query("page") page: Int = 1): RidePage

    /** `{"data": null}` when there is no active ride. */
    @GET("rides/active")
    suspend fun activeRide(): DataEnvelope<RideDto?>

    @GET("rides/{id}")
    suspend fun ride(@Path("id") id: Long): DataEnvelope<RideDto>

    @POST("rides/{id}/cancel")
    suspend fun cancelRide(@Path("id") id: Long, @Body body: CancelRideRequest): DataEnvelope<RideDto>

    @POST("rides/{id}/rate")
    suspend fun rateRide(@Path("id") id: Long, @Body body: RateRideRequest): MessageResponse

    @POST("rides/{id}/sos")
    suspend fun sos(@Path("id") id: Long, @Body body: SosRequest): SosResponse
}

@Serializable
data class HealthResponse(
    val status: String,
    val time: String? = null,
)
