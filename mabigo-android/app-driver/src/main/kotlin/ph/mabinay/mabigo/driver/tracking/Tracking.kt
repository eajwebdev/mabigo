package ph.mabinay.mabigo.driver.tracking

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import ph.mabinay.mabigo.core.database.dao.QueuedLocationDao
import ph.mabinay.mabigo.core.database.entity.QueuedLocationEntity
import ph.mabinay.mabigo.core.database.entity.toQueuedEntity
import ph.mabinay.mabigo.core.model.LocationFix
import ph.mabinay.mabigo.core.network.ApiResult
import ph.mabinay.mabigo.core.network.error.ApiError
import ph.mabinay.mabigo.core.network.safeApiCall
import ph.mabinay.mabigo.core.realtime.ExponentialBackoff
import ph.mabinay.mabigo.core.realtime.RealtimeConnectionState
import ph.mabinay.mabigo.driver.data.DriverApi
import ph.mabinay.mabigo.driver.data.LocationBatchRequest
import ph.mabinay.mabigo.driver.data.LocationBatchResponse
import ph.mabinay.mabigo.driver.data.LocationPointDto
import ph.mabinay.mabigo.driver.data.OfferDto
import javax.inject.Inject
import javax.inject.Singleton

/** GPS request settings (brief 3.3): idle 15 s / 25 m, on a trip 4 s / 10 m. */
data class TrackingSpec(val intervalMs: Long, val minDistanceM: Float) {
    companion object {
        val IDLE = TrackingSpec(15_000, 25f)
        val TRIP = TrackingSpec(4_000, 10f)

        /** The API tells the app which interval to use after each batch. */
        fun from(response: LocationBatchResponse): TrackingSpec = response.tracking
            ?.let { TrackingSpec(it.intervalSeconds * 1_000L, it.minDistanceM.toFloat()) }
            ?: if (response.onRide) TRIP else IDLE
    }
}

/** Why tracking was stopped by the server (heartbeat). */
enum class StopReason { NotApproved, Suspended, LicenseExpired }

fun ApiError.stopReason(): StopReason? = when {
    this is ApiError.NotApproved -> StopReason.NotApproved
    this is ApiError.Suspended -> StopReason.Suspended
    code == "LICENSE_EXPIRED" -> StopReason.LicenseExpired
    else -> null
}

/** Points waiting in Room `queued_locations` (offline-first). */
interface LocationQueue {
    suspend fun add(fix: LocationFix, rideId: Long?)
    suspend fun oldest(limit: Int): List<QueuedLocationEntity>
    suspend fun remove(ids: List<Long>)
    suspend fun markAttempt(ids: List<Long>)
    fun count(): Flow<Int>
}

class RoomLocationQueue @Inject constructor(private val dao: QueuedLocationDao) : LocationQueue {
    override suspend fun add(fix: LocationFix, rideId: Long?) { dao.insert(fix.toQueuedEntity(rideId)) }
    override suspend fun oldest(limit: Int) = dao.oldest(limit)
    override suspend fun remove(ids: List<Long>) = dao.deleteByIds(ids)
    override suspend fun markAttempt(ids: List<Long>) = dao.markAttempt(ids)
    override fun count() = dao.observeCount()
}

fun interface LocationBatchApi {
    suspend fun send(points: List<QueuedLocationEntity>, sentAt: Long): ApiResult<LocationBatchResponse>
}

class ApiLocationBatch @Inject constructor(private val api: DriverApi) : LocationBatchApi {
    override suspend fun send(points: List<QueuedLocationEntity>, sentAt: Long) = safeApiCall {
        api.location(
            LocationBatchRequest(
                points.map { LocationPointDto(it.lat, it.lng, it.accuracyMeters?.toDouble(), it.speedMetersPerSecond?.toDouble(), it.bearingDegrees?.toDouble(), it.recordedAtMillis) },
                sentAt,
            ),
        )
    }
}

/**
 * Sends queued points to `POST /driver/location` in batches (oldest first, max 100).
 * Points are deleted only after the API accepted the batch; on failure they stay and
 * the next attempt waits with exponential backoff. NOT_APPROVED / SUSPENDED /
 * LICENSE_EXPIRED stop tracking (heartbeat).
 */
class LocationSender(
    private val queue: LocationQueue,
    private val api: LocationBatchApi,
    private val backoff: ExponentialBackoff = ExponentialBackoff(baseMs = 2_000, maxMs = 60_000),
    private val clock: () -> Long = System::currentTimeMillis,
) {
    sealed interface Outcome {
        data object Empty : Outcome
        data class Sent(val count: Int, val response: LocationBatchResponse) : Outcome
        data class Failed(val error: ApiError, val retryInMs: Long) : Outcome
        data class Stop(val reason: StopReason) : Outcome
    }

    suspend fun sendOnce(): Outcome {
        val batch = queue.oldest(MAX_BATCH)
        if (batch.isEmpty()) return Outcome.Empty
        return when (val r = api.send(batch, clock())) {
            is ApiResult.Success -> {
                queue.remove(batch.map { it.id })
                backoff.reset()
                Outcome.Sent(batch.size, r.data)
            }
            is ApiResult.Failure -> r.error.stopReason()?.let { Outcome.Stop(it) } ?: run {
                queue.markAttempt(batch.map { it.id })
                Outcome.Failed(r.error, backoff.nextDelayMs())
            }
        }
    }

    /** Sends everything queued (WorkManager flush). Returns the last outcome. */
    suspend fun drain(): Outcome {
        var last: Outcome = Outcome.Empty
        while (true) {
            val o = sendOnce()
            if (o is Outcome.Sent) {
                last = o
                continue
            }
            return if (o is Outcome.Empty) last else o
        }
    }

    companion object {
        const val MAX_BATCH = 100
    }
}

/** How often the sender posts: every 5 s on a trip, every 15 s when idle (prompt 08). */
fun sendIntervalMs(onRide: Boolean) = if (onRide) 5_000L else 15_000L

/** Live tracking status shared by the service and the screens. */
data class TrackingState(
    val running: Boolean = false,
    val spec: TrackingSpec = TrackingSpec.IDLE,
    val onRide: Boolean = false,
    val activeRideId: Long? = null,
    val queued: Int = 0,
    val lastSentAtMillis: Long? = null,
    /** Last successful call to the API (batch, heartbeat or offer poll): drives the connection chip. */
    val lastContactAtMillis: Long? = null,
    val stopReason: StopReason? = null,
)

/**
 * Offers without the socket (prompt 09 fallback ladder): while online and idle, poll
 * `GET /driver/offers/current` every [intervalMs] when the socket is not connected, and for
 * [graceAfterConnectMs] after it (re)connects, because the API skips broadcasts for 30 s after
 * a Reverb failure. FCM `RideOffered` is the last rung (DriverMessagingService).
 */
class OfferFallbackPoller(
    private val connection: StateFlow<RealtimeConnectionState>,
    private val fetch: suspend () -> ApiResult<OfferDto?>,
    private val isIdle: () -> Boolean,
    private val onOffer: (OfferDto) -> Unit,
    private val onContact: () -> Unit,
    private val now: () -> Long = System::currentTimeMillis,
    private val intervalMs: Long = 5_000,
    private val graceAfterConnectMs: Long = 35_000,
) {
    /** Pure decision, unit tested. */
    fun shouldPoll(state: RealtimeConnectionState, connectedSinceMillis: Long?, nowMillis: Long, idle: Boolean): Boolean =
        idle && (!state.isConnected || connectedSinceMillis == null || nowMillis - connectedSinceMillis < graceAfterConnectMs)

    suspend fun run() {
        var connectedSince: Long? = null
        while (currentCoroutineContext().isActive) {
            val state = connection.value
            val t = now()
            connectedSince = if (state.isConnected) connectedSince ?: t else null
            if (shouldPoll(state, connectedSince, t, isIdle())) {
                when (val r = fetch()) {
                    is ApiResult.Success -> {
                        onContact()
                        r.data?.let(onOffer)
                    }
                    is ApiResult.Failure -> Unit
                }
            }
            delay(intervalMs)
        }
    }
}

@Singleton
class TrackingStateStore @Inject constructor() {
    private val _state = MutableStateFlow(TrackingState())
    val state: StateFlow<TrackingState> = _state.asStateFlow()
    fun update(transform: (TrackingState) -> TrackingState) = _state.update(transform)
}

/** "Online mode" the driver chose (survives app restarts; never auto-starts the service). */
@Singleton
class OnlineModeStore @Inject constructor(private val dataStore: DataStore<Preferences>) {
    private val online = booleanPreferencesKey("driver_online_mode")
    private val bgExplained = booleanPreferencesKey("driver_bg_location_explained")
    val isOnline: Flow<Boolean> = dataStore.data.map { it[online] ?: false }
    suspend fun set(value: Boolean) { dataStore.edit { it[online] = value } }
    suspend fun current() = isOnline.first()
    val backgroundLocationExplained: Flow<Boolean> = dataStore.data.map { it[bgExplained] ?: false }
    suspend fun setBackgroundLocationExplained() { dataStore.edit { it[bgExplained] = true } }
}

/** The offer currently shown (from Reverb, FCM or GET /driver/offers/current). */
/** [silenced]: the driver tapped Accept, so the ring stops while the API answers. */
data class OfferState(val offer: OfferDto, val receivedAtMillis: Long, val closedReason: String? = null, val silenced: Boolean = false)

@Singleton
class OfferStore @Inject constructor() {
    private val _current = MutableStateFlow<OfferState?>(null)
    val current: StateFlow<OfferState?> = _current.asStateFlow()

    fun show(offer: OfferDto, now: Long = System.currentTimeMillis()) {
        if (_current.value?.offer?.rideId != offer.rideId) _current.value = OfferState(offer, now)
    }

    /** RideTaken / RideOfferClosed for the offer on screen. */
    fun close(rideId: Long, reason: String?) = _current.update { s -> if (s?.offer?.rideId == rideId) s.copy(closedReason = reason ?: "closed") else s }

    fun silence() = _current.update { it?.copy(silenced = true) }

    fun clear() { _current.value = null }
}
