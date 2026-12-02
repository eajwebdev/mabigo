package ph.mabinay.mabigo

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.Dispatchers
import org.junit.rules.TestWatcher
import org.junit.runner.Description
import ph.mabinay.mabigo.core.database.repository.LookupRepository
import ph.mabinay.mabigo.core.location.GpsCheckResult
import ph.mabinay.mabigo.core.location.LocationPermissionStatus
import ph.mabinay.mabigo.core.model.AppConfig
import ph.mabinay.mabigo.core.model.Barangay
import ph.mabinay.mabigo.core.model.DropOff
import ph.mabinay.mabigo.core.model.GeoPoint
import ph.mabinay.mabigo.core.model.GuestProfile
import ph.mabinay.mabigo.core.model.LocationFix
import ph.mabinay.mabigo.core.model.RideStatus
import ph.mabinay.mabigo.core.model.VehicleType
import ph.mabinay.mabigo.core.network.ApiResult
import ph.mabinay.mabigo.core.network.NetworkMonitor
import ph.mabinay.mabigo.core.network.error.ApiError
import ph.mabinay.mabigo.core.network.error.ApiErrorMapper
import ph.mabinay.mabigo.core.network.model.DriverCardDto
import ph.mabinay.mabigo.core.network.model.FareEstimateDto
import ph.mabinay.mabigo.core.network.model.GoogleProfileDto
import ph.mabinay.mabigo.core.network.model.OtpRequestResponse
import ph.mabinay.mabigo.core.network.model.RideDto
import ph.mabinay.mabigo.core.network.model.RidePage
import ph.mabinay.mabigo.core.network.model.RidePointDto
import ph.mabinay.mabigo.core.network.model.SosResponse
import ph.mabinay.mabigo.core.realtime.ride.RideTracker
import ph.mabinay.mabigo.core.realtime.ride.RideUpdate
import ph.mabinay.mabigo.data.AddressResolver
import ph.mabinay.mabigo.data.BookedRide
import ph.mabinay.mabigo.data.BookingRequest
import ph.mabinay.mabigo.data.GuestRepository
import ph.mabinay.mabigo.data.LocationAccess
import ph.mabinay.mabigo.data.RideRepository

@OptIn(ExperimentalCoroutinesApi::class)
class MainDispatcherRule(val dispatcher: TestDispatcher = UnconfinedTestDispatcher()) : TestWatcher() {
    override fun starting(description: Description) = Dispatchers.setMain(dispatcher)
    override fun finished(description: Description) = Dispatchers.resetMain()
}

/** API error as the server sends it, through the real mapper. */
fun apiError(status: Int, code: String, message: String = "msg", errors: String = "{}"): ApiError =
    ApiErrorMapper.fromHttp(status, """{"message":"$message","errors":$errors,"code":"$code"}""")

fun sampleRide(id: Long = 7, status: RideStatus = RideStatus.Searching, driver: DriverCardDto? = null) = RideDto(
    id = id, code = "MG-$id", status = status,
    pickup = RidePointDto(9.7296, 122.9237, address = "Poblacion"), dropoff = RidePointDto(9.74, 122.93, label = "Market"),
    fareEstimate = 45.0, driver = driver, shareUrl = "https://mabigo.example/t/x",
)

val sampleDriver = DriverCardDto(id = 3, name = "Pedro Santos", phone = "+639171234567", plate = "ABC 1234", lguVerified = true)

class FakeNetworkMonitor(online: Boolean = true) : NetworkMonitor {
    val state = MutableStateFlow(online)
    override val isOnline: Flow<Boolean> = state
}

class FakeLookups(config: AppConfig = AppConfig()) : LookupRepository {
    override val config = MutableStateFlow(config)
    override suspend fun refreshConfig(): ApiResult<AppConfig> = ApiResult.Success(config.value)
    override suspend fun refreshLists(): ApiResult<Unit> = ApiResult.Success(Unit)
    override fun barangays(): Flow<List<Barangay>> = flowOf(emptyList())
    override suspend fun searchDropOffs(query: String, limit: Int): List<DropOff> = emptyList()
    override suspend fun nearestBarangay(point: GeoPoint): Barangay? = null
}

class FakeLocation(var status: LocationPermissionStatus = LocationPermissionStatus.Precise, var fix: LocationFix? = null) : LocationAccess {
    override fun permission() = status
    override val gpsEnabled: Flow<Boolean> = MutableStateFlow(true)
    override suspend fun checkGps(): GpsCheckResult = GpsCheckResult.Enabled
    override suspend fun current(): LocationFix? = fix
    override fun updates(): Flow<LocationFix> = emptyFlow()
}

class FakeGuests(var sessionResult: ApiResult<GuestProfile>? = null) : GuestRepository {
    override val profile = MutableStateFlow<GuestProfile?>(null)
    val sessionCalls = mutableListOf<Triple<String, String, String?>>()
    var otpRequests = 0
    override suspend fun hasSession() = profile.value != null
    var googleResult: ApiResult<GoogleProfileDto> = ApiResult.Success(GoogleProfileDto("Juan Dela Cruz", "juan@gmail.com"))
    var lastGoogleToken: String? = null
    override suspend fun googleProfile(idToken: String) = googleResult
    override suspend fun startSession(name: String, phone: String, otpCode: String?, googleIdToken: String?): ApiResult<GuestProfile> {
        lastGoogleToken = googleIdToken
        sessionCalls += Triple(name, phone, otpCode)
        return sessionResult ?: ApiResult.Success(GuestProfile(name, phone, true).also { profile.value = it })
    }
    override suspend fun requestOtp(phone: String): ApiResult<OtpRequestResponse> { otpRequests++; return ApiResult.Success(OtpRequestResponse()) }
    override suspend fun updateProfile(name: String, phone: String, otpCode: String?) = ApiResult.Success(GuestProfile(name, phone, true))
    override suspend fun refreshSession() = true
    override suspend fun registerPushToken(token: String?) {}
    override suspend fun clearAll() { profile.value = null }
}

class FakeRides : RideRepository {
    var bookResult: ApiResult<BookedRide> = ApiResult.Success(BookedRide(sampleRide(), 3))
    var activeResult: ApiResult<RideDto?> = ApiResult.Success(null)
    val booked = mutableListOf<BookingRequest>()
    var cancelReason: String? = null
    var rated: Pair<Int, String?>? = null
    var rateResult: ApiResult<Unit> = ApiResult.Success(Unit)

    override suspend fun book(request: BookingRequest): ApiResult<BookedRide> { booked += request; return bookResult }
    override suspend fun activeRide() = activeResult
    override suspend fun ride(id: Long): ApiResult<RideDto> = ApiResult.Success(sampleRide(id))
    override suspend fun history(page: Int): ApiResult<RidePage> = ApiResult.Success(RidePage())
    override suspend fun cancel(id: Long, reason: String?): ApiResult<RideDto> {
        cancelReason = reason
        return ApiResult.Success(sampleRide(id, RideStatus.Cancelled).copy(cancelledBy = "guest"))
    }
    override suspend fun rate(id: Long, score: Int, comment: String?): ApiResult<Unit> { rated = score to comment; return rateResult }
    var lastSosAt: GeoPoint? = null
    override suspend fun sos(id: Long, at: GeoPoint): ApiResult<SosResponse> {
        lastSosAt = at
        return ApiResult.Success(SosResponse(1, "Help is on the way.", "0917 000 0000", "911"))
    }
    override suspend fun fareEstimate(type: VehicleType, from: GeoPoint, to: GeoPoint): ApiResult<FareEstimateDto> =
        ApiResult.Success(FareEstimateDto(distanceKm = 2.5, fare = 45.0, fareLow = 40.0, fareHigh = 55.0))
    override suspend fun nearbyDriverCount(at: GeoPoint, type: VehicleType): ApiResult<Int> = ApiResult.Success(4)
}

class FakeTracker : RideTracker {
    val updates = MutableSharedFlow<RideUpdate>(replay = 16)
    override fun track(rideId: Long): Flow<RideUpdate> = updates
}

val fakeAddresses = AddressResolver { "Poblacion, Mabinay" }
