package ph.mabinay.mabigo.ui.ride

import ph.mabinay.mabigo.core.map.MarkerSmoothing
import ph.mabinay.mabigo.core.model.Eta
import ph.mabinay.mabigo.core.model.GeoPoint
import ph.mabinay.mabigo.core.model.RideStatus
import ph.mabinay.mabigo.core.model.SpeedSample
import ph.mabinay.mabigo.core.model.SpeedWindow
import ph.mabinay.mabigo.core.model.VehicleType
import ph.mabinay.mabigo.core.network.SosDelivery
import ph.mabinay.mabigo.core.network.error.ApiError
import ph.mabinay.mabigo.core.network.model.DriverCardDto
import ph.mabinay.mabigo.core.network.model.RideDto
import ph.mabinay.mabigo.core.realtime.ride.RideUpdate
import ph.mabinay.mabigo.core.model.format.Dates
import ph.mabinay.mabigo.core.ui.ConnectionStatus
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


data class RideUiState(
    val rideId: Long,
    val ride: RideDto? = null,
    val status: RideStatus? = null,
    val driver: DriverCardDto? = null,
    val driverPosition: GeoPoint? = null,
    val driverBearing: Float? = null,
    /** When the newest driver position was recorded (device clock). */
    val lastLocationAtMillis: Long? = null,
    /** Last update from the server (socket event or successful poll), for the connection chip. */
    val lastContactMillis: Long? = null,
    /** `eta_minutes` of the last snapshot and when it arrived. */
    val serverEtaMinutes: Int? = null,
    val serverEtaAtMillis: Long? = null,
    /** A driver position newer than the last snapshot arrived (socket): compute the ETA locally. */
    val positionSinceServerEta: Boolean = false,
    /** Driver positions of the last 60 s, for the local ETA. */
    val speed: SpeedWindow = SpeedWindow(),
    val nowMillis: Long = 0,
    /** Socket connected + subscribed. False = polling GET /rides/{id} every 5 s. */
    val isLive: Boolean = false,
    /** No socket server configured: polling is the normal mode, so the chip shows Live while polls succeed. */
    val pollingOnly: Boolean = false,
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
    /** SOS for this ride (prompt 10): Sending (queued while offline) -> Sent / Failed. */
    val sos: SosDelivery = SosDelivery.Idle,
    val lguHotline: String? = null,
    val emergencyNumber: String = "911",
) {
    val stage: RideStage get() = RideStage.of(status)

    /** Share trip only while the ride is active and the API gave a /t/{token} link. */
    val canShare: Boolean get() = stage.isTracking && ride?.shareUrl != null

    val secondsSinceUpdate: Long?
        get() = lastLocationAtMillis?.let { ((nowMillis - it) / 1000).coerceAtLeast(0) }

    /** "Last updated X s ago" is shown once the driver position is this old. */
    val isStale: Boolean get() = stage.isTracking && (secondsSinceUpdate ?: 0) >= STALE_AFTER_SECONDS

    /** Chip: "Live", "Reconnecting…" or "Offline: last updated 40 s ago". */
    val connection: ConnectionStatus
        get() = ConnectionStatus.of(isLive, isOnline, lastContactMillis?.let { ((nowMillis - it) / 1000).coerceAtLeast(0) }, pollingOnly)

    /** Where the driver is heading now: pickup until arrived, drop-off on the trip. */
    val etaTarget: GeoPoint?
        get() = when (stage) {
            RideStage.DriverComing -> ride?.pickup?.point
            RideStage.OnTrip -> ride?.dropoff?.point
            else -> null
        }

    /** "about N min" (prompt 09): server value while fresh, else computed from the live position. */
    val etaMinutes: Int?
        get() {
            val target = etaTarget ?: return null
            val local = driverPosition?.let { from ->
                Eta.minutes(from, target, speed.averageKmh(nowMillis), ride?.vehicleType ?: VehicleType.HabalHabal)
            }
            return Eta.choose(serverEtaMinutes, serverEtaAtMillis, positionSinceServerEta, local, nowMillis)
        }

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
            lastContactMillis = now,
            nowMillis = now,
        )
        is RideUpdate.DriverMoved -> {
            val loc = update.location
            val recorded = Dates.parseMillis(loc.recordedAt)?.coerceAtMost(now) ?: now
            val contact = state.copy(lastContactMillis = now, nowMillis = now)
            when {
                // older than what we show: ignore (out-of-order delivery)
                state.lastLocationAtMillis != null && recorded < state.lastLocationAtMillis -> contact
                // too inaccurate to show (> 100 m)
                !MarkerSmoothing.isUsable(loc.accuracy) -> contact
                else -> {
                    val point = GeoPoint(loc.lat, loc.lng)
                    contact.copy(
                        driverPosition = point,
                        driverBearing = loc.bearing?.toFloat(),
                        lastLocationAtMillis = recorded,
                        positionSinceServerEta = true,
                        speed = state.speed + SpeedSample(point, recorded, loc.speed),
                    )
                }
            }
        }
        is RideUpdate.Live -> state.copy(isLive = update.isLive, pollingOnly = update.pollingOnly)
        is RideUpdate.FetchFailed -> if (state.ride == null) state.copy(loadError = update.error.toUiTextSafe()) else state
    }

    fun applySnapshot(state: RideUiState, ride: RideDto, now: Long): RideUiState {
        val loc = ride.driverLocation
        val locAt = loc?.let { l ->
            l.ageSeconds?.let { now - it * 1000L } ?: Dates.parseMillis(l.recordedAt)?.coerceAtMost(now) ?: now
        }
        val newer = locAt != null && MarkerSmoothing.isUsable(loc.accuracy) &&
            (state.lastLocationAtMillis == null || locAt >= state.lastLocationAtMillis)
        val point = if (newer) GeoPoint(loc.lat, loc.lng) else null
        return state.copy(
            ride = ride,
            status = ride.status,
            driver = ride.driver ?: state.driver,
            driverPosition = point ?: state.driverPosition,
            lastLocationAtMillis = if (newer) locAt else state.lastLocationAtMillis,
            speed = if (point != null && locAt != null) state.speed + SpeedSample(point, locAt) else state.speed,
            serverEtaMinutes = ride.etaMinutes,
            serverEtaAtMillis = now,
            positionSinceServerEta = false,
            lastContactMillis = now,
            cancelledBy = ride.cancelledBy ?: state.cancelledBy,
            rated = state.rated || ride.rating != null || (ride.status == RideStatus.Completed && !ride.canRate),
            loadError = null,
            nowMillis = now,
        )
    }

    private fun ApiError.toUiTextSafe(): UiText = toUiText()
}
