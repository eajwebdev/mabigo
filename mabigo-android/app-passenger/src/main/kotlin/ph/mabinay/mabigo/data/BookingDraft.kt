package ph.mabinay.mabigo.data

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import ph.mabinay.mabigo.core.model.DropOff
import ph.mabinay.mabigo.core.model.GeoPoint
import ph.mabinay.mabigo.core.model.VehicleType
import javax.inject.Inject
import javax.inject.Singleton

/** The booking form, shared by the Home screen and the drop-off search screen. */
data class BookingDraft(
    val pickup: GeoPoint? = null,
    /** True once the passenger dragged the pin: GPS updates no longer move it. */
    val pickupMovedByUser: Boolean = false,
    val pickupDetails: String = "",
    val dropOff: DropOff? = null,
    /** "Choose on map": the next map tap sets the drop-off. */
    val pickingDropOffOnMap: Boolean = false,
    val vehicle: VehicleType = VehicleType.HabalHabal,
    val passengers: Int = 1,
    val note: String = "",
)

@Singleton
class BookingDraftStore @Inject constructor() {
    private val _draft = MutableStateFlow(BookingDraft())
    val draft: StateFlow<BookingDraft> = _draft.asStateFlow()

    fun update(transform: (BookingDraft) -> BookingDraft) = _draft.update(transform)

    /** After a finished ride: keep pickup and vehicle, clear the rest. */
    fun resetForNextRide() = _draft.update {
        BookingDraft(pickup = it.pickup, pickupMovedByUser = false, vehicle = it.vehicle)
    }
}
