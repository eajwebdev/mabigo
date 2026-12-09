package ph.mabinay.mabigo.driver

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.serialization.json.JsonPrimitive
import org.junit.rules.TestWatcher
import org.junit.runner.Description
import ph.mabinay.mabigo.core.database.entity.QueuedLocationEntity
import ph.mabinay.mabigo.core.location.GpsCheckResult
import ph.mabinay.mabigo.core.location.LocationAccuracy
import ph.mabinay.mabigo.core.location.LocationClient
import ph.mabinay.mabigo.core.location.LocationPermissionStatus
import ph.mabinay.mabigo.core.model.DriverStatus
import ph.mabinay.mabigo.core.model.GeoPoint
import ph.mabinay.mabigo.core.model.LocationFix
import ph.mabinay.mabigo.core.model.RideStatus
import ph.mabinay.mabigo.core.network.ApiResult
import ph.mabinay.mabigo.core.network.NetworkMonitor
import ph.mabinay.mabigo.core.realtime.RealtimeClient
import ph.mabinay.mabigo.core.realtime.RealtimeConnectionState
import ph.mabinay.mabigo.core.realtime.RealtimeEvent
import ph.mabinay.mabigo.core.network.error.ApiError
import ph.mabinay.mabigo.core.network.error.ApiErrorMapper
import ph.mabinay.mabigo.core.network.model.OtpRequestResponse
import ph.mabinay.mabigo.core.network.model.RideDto
import ph.mabinay.mabigo.core.network.model.RidePage
import ph.mabinay.mabigo.core.network.model.RidePointDto
import ph.mabinay.mabigo.core.network.model.SosResponse
import ph.mabinay.mabigo.driver.data.Availability
import ph.mabinay.mabigo.driver.data.AvailabilityResponse
import ph.mabinay.mabigo.driver.data.DeviceAccess
import ph.mabinay.mabigo.driver.data.DriverAccount
import ph.mabinay.mabigo.driver.data.DriverGoogleResponse
import ph.mabinay.mabigo.driver.data.DriverRides
import ph.mabinay.mabigo.driver.data.DriverSelfDto
import ph.mabinay.mabigo.driver.data.LicenseDto
import ph.mabinay.mabigo.driver.data.OfferDto
import ph.mabinay.mabigo.driver.data.StatsDto
import ph.mabinay.mabigo.driver.data.TripStep
import ph.mabinay.mabigo.driver.data.UploadResponse
import ph.mabinay.mabigo.driver.tracking.LocationQueue
import java.io.File
import kotlin.io.path.createTempDirectory

@OptIn(ExperimentalCoroutinesApi::class)
class MainDispatcherRule(val dispatcher: TestDispatcher = UnconfinedTestDispatcher()) : TestWatcher() {
    override fun starting(description: Description) = Dispatchers.setMain(dispatcher)
    override fun finished(description: Description) = Dispatchers.resetMain()
}

fun apiError(status: Int, code: String, message: String = "msg", errors: String = "{}"): ApiError =
    ApiErrorMapper.fromHttp(status, """{"message":"$message","errors":$errors,"code":"$code"}""")

fun tempDataStore() = PreferenceDataStoreFactory.create { File(createTempDirectory("ds").toFile(), "t.preferences_pb") }

fun driver(status: DriverStatus = DriverStatus.Approved, canGoOnline: Boolean = status == DriverStatus.Approved, daysLeft: Int? = 200, expired: Boolean = false) =
    DriverSelfDto(id = 22, status = status, canGoOnline = canGoOnline, license = LicenseDto(licenseNo = "N01", expiresAt = "2028-01-01", daysUntilExpiry = daysLeft, expired = expired))

fun ride(status: RideStatus = RideStatus.Accepted, arrivedAt: String? = null, noShowAt: String? = null) = RideDto(
    id = 7, code = "MBG-7", status = status, pickup = RidePointDto(9.73, 122.92), dropoff = RidePointDto(9.74, 122.93),
    arrivedAt = arrivedAt, noShowAllowedAt = noShowAt,
)

fun offer(expiresAt: String? = null, timeout: Int = 20) =
    OfferDto(rideId = 7, pickup = RidePointDto(9.73, 122.92), dropoff = RidePointDto(9.74, 122.93), expiresAt = expiresAt, timeoutSeconds = timeout)

class FakeNetwork : NetworkMonitor { override val isOnline: Flow<Boolean> = MutableStateFlow(true) }

class FakeRealtime : RealtimeClient {
    val state = MutableStateFlow<RealtimeConnectionState>(RealtimeConnectionState.Idle)
    override val connectionState: StateFlow<RealtimeConnectionState> = state
    override val events: SharedFlow<RealtimeEvent> = MutableSharedFlow()
    override fun connect() {}
    override fun disconnect() {}
    override fun channel(name: String): Flow<RealtimeEvent> = emptyFlow()
}
class FakeAccount(var me: DriverSelfDto = driver()) : DriverAccount {
    override val self = MutableStateFlow<DriverSelfDto?>(me)
    var refreshResult: ApiResult<DriverSelfDto>? = null
    var submitResult: ApiResult<DriverSelfDto>? = null
    val profileUpdates = mutableListOf<Map<String, JsonPrimitive>>()
    var profileResult: ApiResult<DriverSelfDto>? = null
    override suspend fun isLoggedIn() = true
    override suspend fun requestOtp(phone: String) = ApiResult.Success(OtpRequestResponse(debugCode = "123456"))
    var googleResult: ApiResult<DriverGoogleResponse> = ApiResult.Success(DriverGoogleResponse(linked = false, name = "Pedro Reyes", email = "pedro@gmail.com"))
    var verifiedWithGoogle: String? = null
    override suspend fun verifyOtp(phone: String, code: String, googleIdToken: String?): ApiResult<DriverSelfDto> {
        verifiedWithGoogle = googleIdToken
        return ApiResult.Success(me)
    }
    var googlePhone: String? = null
    override suspend fun google(idToken: String, phone: String?) = googleResult.also { googlePhone = phone }
    override suspend fun refresh(): ApiResult<DriverSelfDto> = (refreshResult ?: ApiResult.Success(me)).also { if (it is ApiResult.Success) self.value = it.data }
    override suspend fun updateProfile(fields: Map<String, JsonPrimitive>): ApiResult<DriverSelfDto> { profileUpdates += fields; return profileResult ?: ApiResult.Success(me) }
    override suspend fun uploadDocument(type: String, jpeg: File, onProgress: (Float) -> Unit): ApiResult<UploadResponse> = error("unused")
    override suspend fun submit(): ApiResult<DriverSelfDto> = submitResult ?: ApiResult.Success(me.copy(status = DriverStatus.Pending))
    override suspend fun stats() = ApiResult.Success(StatsDto(3, 135.0, ratingAvg = 4.8, ratingCount = 10))
    override suspend fun registerPushToken(token: String?) {}
    override suspend fun logout() {}
}

class FakeAvailability : Availability {
    var onlineResult: ApiResult<AvailabilityResponse> = ApiResult.Success(AvailabilityResponse(true))
    var onlineCalls = 0
    var offlineCalls = 0
    override suspend fun goOnline(at: LocationFix?): ApiResult<AvailabilityResponse> { onlineCalls++; return onlineResult }
    override suspend fun goOffline(): ApiResult<AvailabilityResponse> { offlineCalls++; return ApiResult.Success(AvailabilityResponse(false)) }
}

class FakeRides : DriverRides {
    var acceptResult: ApiResult<RideDto> = ApiResult.Success(ride())
    var active: RideDto? = null
    var current: OfferDto? = null
    val declined = mutableListOf<Long>()
    override suspend fun currentOffer() = ApiResult.Success(current)
    override suspend fun accept(rideId: Long) = acceptResult
    override suspend fun decline(rideId: Long): ApiResult<Unit> { declined += rideId; return ApiResult.Success(Unit) }
    override suspend fun activeRide() = ApiResult.Success(active)
    override suspend fun ride(rideId: Long) = ApiResult.Success(ride())
    override suspend fun step(rideId: Long, step: TripStep) = ApiResult.Success(ride())
    override suspend fun cancel(rideId: Long, reason: String) = ApiResult.Success(ride(RideStatus.Cancelled))
    override suspend fun sos(rideId: Long, at: GeoPoint) = ApiResult.Success(SosResponse(1, "Help is on the way"))
    override suspend fun history(page: Int) = ApiResult.Success(RidePage())
}

class FakeDevice(var permission: LocationPermissionStatus = LocationPermissionStatus.Precise, var gps: GpsCheckResult = GpsCheckResult.Enabled) : DeviceAccess {
    override fun locationPermission() = permission
    override fun needsBackgroundLocation() = true
    override fun hasBackgroundLocation() = false
    override val gpsEnabled: Flow<Boolean> = MutableStateFlow(true)
    override suspend fun checkGps() = gps
}

class FakeLocationClient : LocationClient {
    override suspend fun currentLocation(accuracy: LocationAccuracy, timeoutMs: Long) = LocationFix(GeoPoint(9.73, 122.92), 5f, null, null, 0)
    override suspend fun lastKnownLocation(): LocationFix? = null
    override fun locationUpdates(intervalMs: Long, minDistanceMeters: Float, accuracy: LocationAccuracy): Flow<LocationFix> = emptyFlow()
}

/** In-memory queue with Room's ordering (recorded_at, then id). */
class FakeQueue : LocationQueue {
    val rows = mutableListOf<QueuedLocationEntity>()
    private var nextId = 1L
    private val count = MutableStateFlow(0)
    override suspend fun add(fix: LocationFix, rideId: Long?) {
        rows += QueuedLocationEntity(nextId++, fix.point.latitude, fix.point.longitude, fix.accuracyMeters, null, null, fix.timeMillis, rideId)
        count.value = rows.size
    }
    override suspend fun oldest(limit: Int) = rows.sortedWith(compareBy({ it.recordedAtMillis }, { it.id })).take(limit)
    override suspend fun remove(ids: List<Long>) { rows.removeAll { it.id in ids }; count.value = rows.size }
    override suspend fun markAttempt(ids: List<Long>) { rows.replaceAll { if (it.id in ids) it.copy(attempts = it.attempts + 1) else it } }
    override fun count(): StateFlow<Int> = count
}
