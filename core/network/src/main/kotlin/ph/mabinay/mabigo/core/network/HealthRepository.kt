package ph.mabinay.mabigo.core.network

import javax.inject.Inject

/** `GET /health` wrapper used by diagnostics screens. */
class HealthRepository @Inject constructor(
    private val api: MabiGoApi,
) {
    suspend fun check(): ApiResult<HealthResponse> = safeApiCall { api.health() }
}
