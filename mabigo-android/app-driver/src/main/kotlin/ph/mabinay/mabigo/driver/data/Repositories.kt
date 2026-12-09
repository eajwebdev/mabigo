package ph.mabinay.mabigo.driver.data

import android.content.Context
import android.os.Build
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody
import ph.mabinay.mabigo.core.datastore.TokenStore
import ph.mabinay.mabigo.core.model.GeoPoint
import ph.mabinay.mabigo.core.model.LocationFix
import ph.mabinay.mabigo.core.model.format.PhPhone
import ph.mabinay.mabigo.core.network.ApiResult
import ph.mabinay.mabigo.core.network.model.CancelRideRequest
import ph.mabinay.mabigo.core.network.model.FcmTokenRequest
import ph.mabinay.mabigo.core.network.model.OtpRequestResponse
import ph.mabinay.mabigo.core.network.model.PhoneRequest
import ph.mabinay.mabigo.core.network.model.RideDto
import ph.mabinay.mabigo.core.network.model.RidePage
import ph.mabinay.mabigo.core.network.model.SosRequest
import ph.mabinay.mabigo.core.network.model.SosResponse
import ph.mabinay.mabigo.core.network.map
import ph.mabinay.mabigo.core.network.safeApiCall
import ph.mabinay.mabigo.core.realtime.RealtimeChannels
import ph.mabinay.mabigo.core.realtime.RealtimeClient
import ph.mabinay.mabigo.core.realtime.RealtimeEvent
import ph.mabinay.mabigo.driver.push.PushSupport
import ph.mabinay.mabigo.driver.tracking.ApiLocationBatch
import ph.mabinay.mabigo.driver.tracking.LocationBatchApi
import ph.mabinay.mabigo.driver.tracking.LocationQueue
import ph.mabinay.mabigo.driver.tracking.RoomLocationQueue
import retrofit2.Retrofit
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/** Login, registration, documents and status of the signed-in driver. */
interface DriverAccount {
    /** Last `GET /driver/me` (null when logged out or not loaded yet). */
    val self: StateFlow<DriverSelfDto?>
    suspend fun isLoggedIn(): Boolean
    suspend fun requestOtp(phone: String): ApiResult<OtpRequestResponse>
    suspend fun verifyOtp(phone: String, code: String, googleIdToken: String? = null): ApiResult<DriverSelfDto>
    /** Logs in when this Google account is linked to a driver; otherwise the phone must be verified first. */
    suspend fun google(idToken: String, phone: String? = null): ApiResult<DriverGoogleResponse>
    suspend fun refresh(): ApiResult<DriverSelfDto>
    suspend fun updateProfile(fields: Map<String, JsonPrimitive>): ApiResult<DriverSelfDto>
    suspend fun uploadDocument(type: String, jpeg: File, onProgress: (Float) -> Unit): ApiResult<UploadResponse>
    suspend fun submit(): ApiResult<DriverSelfDto>
    suspend fun stats(): ApiResult<StatsDto>
    suspend fun registerPushToken(token: String? = null)
    suspend fun logout()
}

@Singleton
class DefaultDriverAccount @Inject constructor(
    @ApplicationContext private val context: Context,
    private val api: DriverApi,
    private val tokens: TokenStore,
) : DriverAccount {
    private val _self = MutableStateFlow<DriverSelfDto?>(null)
    override val self: StateFlow<DriverSelfDto?> = _self.asStateFlow()

    override suspend fun isLoggedIn() = !tokens.token.first().isNullOrBlank()

    override suspend fun requestOtp(phone: String) =
        safeApiCall { api.requestOtp(PhoneRequest(PhPhone.normalize(phone) ?: phone)) }

    private val device get() = "${Build.MANUFACTURER} ${Build.MODEL}".take(100)

    override suspend fun google(idToken: String, phone: String?): ApiResult<DriverGoogleResponse> = safeApiCall {
        api.google(DriverGoogleRequest(idToken, device, phone?.let { PhPhone.normalize(it) ?: it })).also { r ->
            if (r.linked && r.token != null && r.driver != null) {
                tokens.save(r.token)
                _self.value = r.driver
            }
        }
    }.also { if (it is ApiResult.Success && it.data.linked) registerPushToken() }

    override suspend fun verifyOtp(phone: String, code: String, googleIdToken: String?): ApiResult<DriverSelfDto> = safeApiCall {
        val r = api.verifyOtp(OtpVerifyRequest(PhPhone.normalize(phone) ?: phone, code, device, googleIdToken))
        tokens.save(r.token)
        _self.value = r.driver
        r.driver
    }.also { if (it is ApiResult.Success) registerPushToken() }

    override suspend fun refresh() = safeApiCall { api.me().data }.also { r -> if (r is ApiResult.Success) _self.value = r.data }

    override suspend fun updateProfile(fields: Map<String, JsonPrimitive>) =
        safeApiCall { api.updateProfile(JsonObject(fields)).data }.also { r -> if (r is ApiResult.Success) _self.value = r.data }

    override suspend fun uploadDocument(type: String, jpeg: File, onProgress: (Float) -> Unit): ApiResult<UploadResponse> =
        safeApiCall {
            val part = MultipartBody.Part.createFormData("file", jpeg.name, ProgressRequestBody(jpeg, "image/jpeg".toMediaType(), onProgress))
            api.uploadDocument(type.toRequestBody("text/plain".toMediaType()), part)
        }.also { if (it is ApiResult.Success) refresh() }

    override suspend fun submit() = safeApiCall { api.submit().data }.also { r -> if (r is ApiResult.Success) _self.value = r.data }

    override suspend fun stats() = safeApiCall { api.stats() }

    override suspend fun registerPushToken(token: String?) {
        if (tokens.currentToken().isNullOrBlank()) return
        val fcm = token ?: PushSupport.token(context) ?: return
        safeApiCall { api.fcmToken(FcmTokenRequest(fcm)) }
    }

    override suspend fun logout() {
        safeApiCall { api.logout() }
        tokens.clear()
        _self.value = null
    }
}

/** Offers and trip steps. */
interface DriverRides {
    suspend fun currentOffer(): ApiResult<OfferDto?>
    suspend fun accept(rideId: Long): ApiResult<RideDto>
    suspend fun decline(rideId: Long): ApiResult<Unit>
    suspend fun activeRide(): ApiResult<RideDto?>
    suspend fun ride(rideId: Long): ApiResult<RideDto>
    suspend fun step(rideId: Long, step: TripStep): ApiResult<RideDto>
    suspend fun cancel(rideId: Long, reason: String): ApiResult<RideDto>
    suspend fun sos(rideId: Long, at: GeoPoint): ApiResult<SosResponse>
    suspend fun history(page: Int): ApiResult<RidePage>
}

enum class TripStep { Arrived, Start, Complete, NoShow }

@Singleton
class DefaultDriverRides @Inject constructor(private val api: DriverApi) : DriverRides {
    override suspend fun currentOffer() = safeApiCall { api.currentOffer().data }
    override suspend fun accept(rideId: Long) = safeApiCall { api.accept(rideId).data }
    override suspend fun decline(rideId: Long) = safeApiCall { api.decline(rideId) }.map { }
    override suspend fun activeRide() = safeApiCall { api.activeRide().data }
    override suspend fun ride(rideId: Long) = safeApiCall { api.ride(rideId).data }
    override suspend fun step(rideId: Long, step: TripStep) = safeApiCall {
        when (step) {
            TripStep.Arrived -> api.arrived(rideId)
            TripStep.Start -> api.start(rideId)
            TripStep.Complete -> api.complete(rideId)
            TripStep.NoShow -> api.noShow(rideId)
        }.data
    }
    override suspend fun cancel(rideId: Long, reason: String) = safeApiCall { api.cancel(rideId, CancelRideRequest(reason)).data }
    override suspend fun sos(rideId: Long, at: GeoPoint) = safeApiCall { api.sos(rideId, SosRequest(at.latitude, at.longitude)) }
    override suspend fun history(page: Int) = safeApiCall { api.rides(page) }
}

/** `POST /driver/online` / `offline`. */
interface Availability {
    suspend fun goOnline(at: LocationFix?): ApiResult<AvailabilityResponse>
    suspend fun goOffline(): ApiResult<AvailabilityResponse>
}

@Singleton
class DefaultAvailability @Inject constructor(private val api: DriverApi) : Availability {
    override suspend fun goOnline(at: LocationFix?) = safeApiCall {
        api.online(OnlineRequest(at?.point?.latitude, at?.point?.longitude, at?.accuracyMeters?.toDouble()))
    }
    override suspend fun goOffline() = safeApiCall { api.offline() }
}

/** Everything that arrives on `private-driver.{id}`. */
sealed interface DriverEvent {
    data class Offered(val offer: OfferDto) : DriverEvent
    data class Taken(val rideId: Long) : DriverEvent
    data class OfferClosed(val rideId: Long, val reason: String?) : DriverEvent
    data class StatusChanged(val status: ph.mabinay.mabigo.core.model.DriverStatus, val reason: String?) : DriverEvent
    data class WentOffline(val reason: String?) : DriverEvent
}

fun interface DriverEventSource {
    fun events(driverId: Long): Flow<DriverEvent>
}

class RealtimeDriverEventSource @Inject constructor(
    private val realtime: RealtimeClient,
    private val json: Json,
) : DriverEventSource {
    override fun events(driverId: Long): Flow<DriverEvent> {
        realtime.connect()
        return realtime.channel(RealtimeChannels.driver(driverId)).mapNotNull { e -> (e as? RealtimeEvent.Message)?.let(::decode) }
    }

    fun decode(m: RealtimeEvent.Message): DriverEvent? = runCatching {
        when (m.name) {
            "RideOffered" -> DriverEvent.Offered(json.decodeFromString(OfferDto.serializer(), m.data))
            "RideTaken" -> DriverEvent.Taken(json.decodeFromString(RideClosedPayload.serializer(), m.data).rideId)
            "RideOfferClosed" -> json.decodeFromString(RideClosedPayload.serializer(), m.data).let { DriverEvent.OfferClosed(it.rideId, it.reason) }
            "DriverStatusChanged" -> json.decodeFromString(DriverStatusPayload.serializer(), m.data).let { DriverEvent.StatusChanged(it.status, it.reason) }
            "DriverWentOffline" -> DriverEvent.WentOffline(json.decodeFromString(WentOfflinePayload.serializer(), m.data).reason)
            else -> null
        }
    }.getOrNull()
}

@Module
@InstallIn(SingletonComponent::class)
abstract class DriverDataModule {
    @Binds abstract fun account(impl: DefaultDriverAccount): DriverAccount
    @Binds abstract fun rides(impl: DefaultDriverRides): DriverRides
    @Binds abstract fun availability(impl: DefaultAvailability): Availability
    @Binds abstract fun events(impl: RealtimeDriverEventSource): DriverEventSource
    @Binds abstract fun queue(impl: RoomLocationQueue): LocationQueue
    @Binds abstract fun batchApi(impl: ApiLocationBatch): LocationBatchApi

    companion object {
        @Provides @Singleton
        fun driverApi(retrofit: Retrofit): DriverApi = retrofit.create(DriverApi::class.java)
    }
}
