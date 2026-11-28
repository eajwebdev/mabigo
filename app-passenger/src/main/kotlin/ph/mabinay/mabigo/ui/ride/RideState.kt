package ph.mabinay.mabigo.ui.ride

import ph.mabinay.mabigo.core.model.GeoPoint
import ph.mabinay.mabigo.core.model.RideStatus
import ph.mabinay.mabigo.core.network.error.ApiError
import ph.mabinay.mabigo.core.network.model.DriverCardDto
import ph.mabinay.mabigo.core.network.model.RideDto
import ph.mabinay.mabigo.core.realtime.ride.RideUpdate
import ph.mabinay.mabigo.core.model.format.Dates
import ph.mabinay.mabigo.core.ui.UiText
import ph.mabinay.mabigo.core.ui.toUiText

/** Which passenger screen is showing (prompt 07 screens 3-6 + endings). */
enum class RideStage {
    Loading,
    Searching,
    DriverComing,
    DriverArrived,
    OnTrip,
    Completed,
    Cancelled,
    Expired,
    NoShow,
    ;

    val isTracking: Boolean get() = this == DriverComing || this == DriverArrived || this == OnTrip
    val isFinished: Boolean get() = this == Completed || this == Cancelled || this == Expired || this == NoShow

    companion object {
        fun of(status: RideStatus?): RideStage = when (status) {
            null -> Loading
            RideStatus.Searching -> Searching
            RideStatus.Accepted -> DriverComing
            RideStatus.Arrived -> DriverArrived
            RideStatus.OnTrip -> OnTrip
            RideStatus.Completed -> Completed
            RideStatus.Cancelled -> Cancelled
            RideStatus.Expired -> Expired
            RideStatus.NoShow -> NoShow
        }
    }
}

sealed interface SosState {
    data object Idle : SosState
    data object Confirming : SosState
    data object Sending : SosState
    data class Sent(val message: String?, val hotline: String?, val emergency: String) : SosState
    data class Failed(val message: UiText, val emergency: String) : SosState
}

data class RideUiState(
    val rideId: Long,
    val ride: RideDto? = null,
    val status: RideStatus? = null,
    val driver: DriverCardDto? = null,
    val driverPosition: GeoPoint? = null,
    val driverBearing: Float? = null,
    /** When the newest driver position was recorded (device clock). */
    val lastLocationAtMillis: Long? = null,
    val nowMillis: Long = 0,
    /** Socket connected + subscribed. False = polling GET /rides/{id} every 5 s. */
    val isLive: Boolean = false,
    val isOnline: Boolean = true,
    val gpsEnabled: Boolean = true,
    val loadError: UiText? = null,
    val actionMessage: UiText? = null,
    val cancelledBy: String? = null,
    val showCancelDialog: Boolean = false,
    val cancelling: Boolean = false,
    val ratingScore: Int = 0,
    val ratingComment: String = "",
    val ratingSubmitting: Boolean = false,
    val rated: Boolean = false,
    val sos: SosState = SosState.Idle,
    val lguHotline: String? = null,
    val emergencyNumber: String = "911",
) {
    val stage: RideStage get() = RideStage.of(status)

    val secondsSinceUpdate: Long?
        get() = lastLocationAtMillis?.let { ((nowMillis - it) / 1000).coerceAtLeast(0) }

    /** "Last updated X s ago" is shown once the driver position is this old. */
    val isStale: Boolean get() = stage.isTracking && (secondsSinceUpdate ?: 0) >= STALE_AFTER_SECONDS

    val etaMinutes: Int? get() = ride?.etaMinutes

    companion object {
        const val STALE_AFTER_SECONDS = 20L
    }
}

/** Pure state machine for ride updates (socket events, polling snapshots). Unit tested. */
object RideReducer {

    fun reduce(state: RideUiState, update: RideUpdate, now: Long): RideUiState = when (update) {
        is RideUpdate.Snapshot -> applySnapshot(state, update.ride, now)
        is RideUpdate.StatusChanged -> state.copy(
            status = update.payload.status,
            driver = update.payload.driver ?: state.driver,
            cancelledBy = update.payload.cancelledBy ?: state.cancelledBy,
            nowMillis = now,
        )
        is RideUpdate.DriverMoved -> {
            val recorded = Dates.parseMillis(update.location.recordedAt)?.coerceAtMost(now) ?: now
            if (state.lastLocationAtMillis != null && recorded < state.lastLocationAtMillis) {
                state // older than what we show: ignore (out-of-order delivery)
            } else {
                state.copy(
                    driverPosition = GeoPoint(update.location.lat, update.location.lng),
                    driverBearing = update.location.bearing?.toFloat(),
                    lastLocationAtMillis = recorded,
                    nowMillis = now,
                )
            }
        }
        is RideUpdate.Live -> state.copy(isLive = update.isLive)
        is RideUpdate.FetchFailed -> if (state.ride == null) state.copy(loadError = update.error.toUiTextSafe()) else state
    }

    fun applySnapshot(state: RideUiState, ride: RideDto, now: Long): RideUiState {
        val loc = ride.driverLocation
        val locAt = loc?.let { l ->
            l.ageSeconds?.let { now - it * 1000L } ?: Dates.parseMillis(l.recordedAt)?.coerceAtMost(now) ?: now
        }
        val newer = locAt != null && (state.lastLocationAtMillis == null || locAt >= state.lastLocationAtMillis)
        return state.copy(
            ride = ride,
            status = ride.status,
            driver = ride.driver ?: state.driver,
            driverPosition = if (newer) GeoPoint(loc.lat, loc.lng) else state.driverPosition,
            lastLocationAtMillis = if (newer) locAt else state.lastLocationAtMillis,
            cancelledBy = ride.cancelledBy ?: state.cancelledBy,
            rated = state.rated || ride.rating != null || (ride.status == RideStatus.Completed && !ride.canRate),
            loadError = null,
            nowMillis = now,
        )
    }

    private fun ApiError.toUiTextSafe(): UiText = toUiText()
}
