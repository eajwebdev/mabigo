package ph.mabinay.mabigo.data

import android.content.Context
import android.location.Address
import android.location.Geocoder
import android.os.Build
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import ph.mabinay.mabigo.R
import ph.mabinay.mabigo.core.database.repository.LookupRepository
import ph.mabinay.mabigo.core.model.GeoPoint
import java.io.IOException
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume

/** Human label for a pickup point: street/landmark from Google, else the nearest barangay. */
fun interface AddressResolver {
    suspend fun labelFor(point: GeoPoint): String?
}

@Singleton
class AndroidAddressResolver @Inject constructor(
    @ApplicationContext private val context: Context,
    private val lookups: LookupRepository,
) : AddressResolver {

    override suspend fun labelFor(point: GeoPoint): String? =
        withTimeoutOrNull(GEOCODER_TIMEOUT_MS) { geocode(point) }?.let(::format)
            ?: lookups.nearestBarangay(point)?.let { context.getString(R.string.pickup_near_barangay, it.name) }

    private suspend fun geocode(point: GeoPoint): Address? {
        if (!Geocoder.isPresent()) return null
        val geocoder = Geocoder(context, Locale.getDefault())
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            suspendCancellableCoroutine { cont ->
                geocoder.getFromLocation(point.latitude, point.longitude, 1, object : Geocoder.GeocodeListener {
                    override fun onGeocode(addresses: MutableList<Address>) {
                        if (cont.isActive) cont.resume(addresses.firstOrNull())
                    }

                    override fun onError(errorMessage: String?) {
                        if (cont.isActive) cont.resume(null)
                    }
                })
            }
        } else {
            withContext(Dispatchers.IO) {
                try {
                    @Suppress("DEPRECATION")
                    geocoder.getFromLocation(point.latitude, point.longitude, 1)?.firstOrNull()
                } catch (_: IOException) {
                    null
                } catch (_: IllegalArgumentException) {
                    null
                }
            }
        }
    }

    private fun format(address: Address): String? {
        val line = address.getAddressLine(0)
        if (!line.isNullOrBlank()) return line
        return listOfNotNull(address.thoroughfare, address.subLocality, address.locality)
            .filter { it.isNotBlank() }
            .joinToString(", ")
            .ifBlank { null }
    }

    private companion object {
        const val GEOCODER_TIMEOUT_MS = 6_000L
    }
}
