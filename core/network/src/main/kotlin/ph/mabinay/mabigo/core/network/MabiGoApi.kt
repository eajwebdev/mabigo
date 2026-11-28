package ph.mabinay.mabigo.core.network

import kotlinx.serialization.Serializable
import retrofit2.http.GET

/**
 * Retrofit interface for `/api/v1`. Feature endpoints (guest session, rides, driver
 * registration, ...) are added here in the passenger / driver phases.
 */
interface MabiGoApi {
    /** `GET /api/v1/health` -> `{"status":"ok","time":"ISO8601"}` */
    @GET("health")
    suspend fun health(): HealthResponse
}

@Serializable
data class HealthResponse(
    val status: String,
    val time: String? = null,
)
