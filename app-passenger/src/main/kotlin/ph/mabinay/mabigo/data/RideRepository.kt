package ph.mabinay.mabigo.data

import ph.mabinay.mabigo.core.model.DropOff
import ph.mabinay.mabigo.core.model.GeoPoint
import ph.mabinay.mabigo.core.model.VehicleType
import ph.mabinay.mabigo.core.network.ApiResult
import ph.mabinay.mabigo.core.network.MabiGoApi
import ph.mabinay.mabigo.core.network.model.BookRideRequest
import ph.mabinay.mabigo.core.network.model.CancelRideRequest
import ph.mabinay.mabigo.core.network.model.FareEstimateDto
import ph.mabinay.mabigo.core.network.model.RateRideRequest
import ph.mabinay.mabigo.core.network.model.RideDto
import ph.mabinay.mabigo.core.network.model.RidePage
import ph.mabinay.mabigo.core.network.model.SosRequest
import ph.mabinay.mabigo.core.network.model.SosResponse
import ph.mabinay.mabigo.core.network.model.wireName
import ph.mabinay.mabigo.core.network.safeApiCall
import javax.inject.Inject
import javax.inject.Singleton

/** Everything the passenger needs to book one ride. */
data class BookingRequest(
    val vehicle: VehicleType,
    val pickup: GeoPoint,
    val pickupAddress: String?,
    val pickupDetails: String?,
    val dropOff: DropOff,
    val passengers: Int,
    val note: String?,
)

data class BookedRide(val ride: RideDto, val driversOffered: Int)

interface RideRepository {
    suspend fun book(request: BookingRequest): ApiResult<BookedRide>
    suspend fun activeRide(): ApiResult<RideDto?>
    suspend fun ride(id: Long): ApiResult<RideDto>
    suspend fun history(page: Int): ApiResult<RidePage>
    suspend fun cancel(id: Long, reason: String?): ApiResult<RideDto>
    suspend fun rate(id: Long, score: Int, comment: String?): ApiResult<Unit>
    suspend fun sos(id: Long, at: GeoPoint): ApiResult<SosResponse>
    suspend fun fareEstimate(type: VehicleType, from: GeoPoint, to: GeoPoint): ApiResult<FareEstimateDto>
    suspend fun nearbyDriverCount(at: GeoPoint, type: VehicleType): ApiResult<Int>
}

@Singleton
class DefaultRideRepository @Inject constructor(
    private val api: MabiGoApi,
) : RideRepository {

    override suspend fun book(request: BookingRequest): ApiResult<BookedRide> = safeApiCall {
        val drop = request.dropOff
        val body = BookRideRequest(
            vehicleType = request.vehicle,
            pickupLat = request.pickup.latitude,
            pickupLng = request.pickup.longitude,
            pickupAddress = request.pickupAddress?.take(255),
            pickupDetails = request.pickupDetails?.trim()?.takeIf { it.isNotEmpty() }?.take(255),
            dropoffLat = (drop as? DropOff.Pin)?.point?.latitude,
            dropoffLng = (drop as? DropOff.Pin)?.point?.longitude,
            dropoffPlaceId = (drop as? DropOff.AtPlace)?.place?.id,
            dropoffBarangayId = (drop as? DropOff.AtBarangay)?.barangay?.id,
            dropoffDetails = (drop as? DropOff.Pin)?.label?.take(255),
            passengerCount = request.passengers,
            note = request.note?.trim()?.takeIf { it.isNotEmpty() }?.take(255),
        )
        val response = api.bookRide(body)
        BookedRide(response.data, response.meta?.driversOffered ?: 0)
    }

    override suspend fun activeRide(): ApiResult<RideDto?> = safeApiCall { api.activeRide().data }

    override suspend fun ride(id: Long): ApiResult<RideDto> = safeApiCall { api.ride(id).data }

    override suspend fun history(page: Int): ApiResult<RidePage> = safeApiCall { api.rides(page) }

    override suspend fun cancel(id: Long, reason: String?): ApiResult<RideDto> =
        safeApiCall { api.cancelRide(id, CancelRideRequest(reason)).data }

    override suspend fun rate(id: Long, score: Int, comment: String?): ApiResult<Unit> =
        safeApiCall { api.rateRide(id, RateRideRequest(score, comment?.trim()?.takeIf { it.isNotEmpty() })) }
            .let { if (it is ApiResult.Success) ApiResult.Success(Unit) else it as ApiResult.Failure }

    override suspend fun sos(id: Long, at: GeoPoint): ApiResult<SosResponse> =
        safeApiCall { api.sos(id, SosRequest(at.latitude, at.longitude)) }

    override suspend fun fareEstimate(type: VehicleType, from: GeoPoint, to: GeoPoint): ApiResult<FareEstimateDto> =
        safeApiCall { api.fareEstimate(type.wireName(), "${from.latitude},${from.longitude}", "${to.latitude},${to.longitude}") }

    override suspend fun nearbyDriverCount(at: GeoPoint, type: VehicleType): ApiResult<Int> =
        safeApiCall { api.nearbyDrivers(at.latitude, at.longitude, type.wireName()).count }
}
