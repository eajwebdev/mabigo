package ph.mabinay.mabigo.core.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Mirrors `App\Enums\VehicleType` in mabigo-api. */
@Serializable
enum class VehicleType {
    @SerialName("habal_habal") HabalHabal,
    @SerialName("pedicab") Pedicab,
}

/** Mirrors `App\Enums\RideStatus` in mabigo-api. */
@Serializable
enum class RideStatus {
    @SerialName("searching") Searching,
    @SerialName("accepted") Accepted,
    @SerialName("arrived") Arrived,
    @SerialName("on_trip") OnTrip,
    @SerialName("completed") Completed,
    @SerialName("cancelled") Cancelled,
    @SerialName("expired") Expired,
    @SerialName("no_show") NoShow,
    ;

    val isActive: Boolean get() = this == Searching || this == Accepted || this == Arrived || this == OnTrip
}

/** Mirrors `App\Enums\DriverStatus` in mabigo-api. */
@Serializable
enum class DriverStatus {
    @SerialName("draft") Draft,
    @SerialName("pending") Pending,
    @SerialName("approved") Approved,
    @SerialName("rejected") Rejected,
    @SerialName("resubmit") Resubmit,
    @SerialName("suspended") Suspended,
}
