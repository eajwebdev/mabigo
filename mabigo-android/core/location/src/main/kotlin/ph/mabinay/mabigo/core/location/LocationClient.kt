package ph.mabinay.mabigo.core.location

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import android.os.Build
import android.os.Looper
import com.google.android.gms.location.CurrentLocationRequest
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import ph.mabinay.mabigo.core.model.GeoPoint
import ph.mabinay.mabigo.core.model.LocationFix
import javax.inject.Inject
import javax.inject.Singleton

/** Thrown when a location call is made without ACCESS_FINE/COARSE_LOCATION. */
class LocationPermissionMissingException : SecurityException("Location permission not granted")

/** Accuracy / battery trade-off for location requests. */
enum class LocationAccuracy(val priority: Int) {
    High(Priority.PRIORITY_HIGH_ACCURACY),
    Balanced(Priority.PRIORITY_BALANCED_POWER_ACCURACY),
}

/**
 * Fused location as coroutines/Flows.
 *
 * - Passenger: [currentLocation] for the pickup pin.
 * - Driver: [locationUpdates] (15 s / 25 m idle, 3-4 s / 10 m on trip), collected by the
 *   foreground service in the driver phase.
 */
interface LocationClient {
    /** Fresh fix (or null after [timeoutMs]). Throws [LocationPermissionMissingException]. */
    suspend fun currentLocation(accuracy: LocationAccuracy = LocationAccuracy.High, timeoutMs: Long = 10_000): LocationFix?

    /** Last cached fix, may be old or null. Throws [LocationPermissionMissingException]. */
    suspend fun lastKnownLocation(): LocationFix?

    /**
     * Continuous updates while collected. Emits a fix at most every [intervalMs] and only after
     * moving [minDistanceMeters]. Fails with [LocationPermissionMissingException].
     */
    fun locationUpdates(
        intervalMs: Long,
        minDistanceMeters: Float,
        accuracy: LocationAccuracy = LocationAccuracy.High,
    ): Flow<LocationFix>
}

@Singleton
class FusedLocationClient @Inject constructor(
    @ApplicationContext private val context: Context,
    private val fused: FusedLocationProviderClient,
) : LocationClient {

    @OptIn(ExperimentalCoroutinesApi::class) // Task.await(CancellationTokenSource)
    @SuppressLint("MissingPermission") // checked by ensurePermission()
    override suspend fun currentLocation(accuracy: LocationAccuracy, timeoutMs: Long): LocationFix? {
        ensurePermission()
        val cts = CancellationTokenSource()
        val request = CurrentLocationRequest.Builder()
            .setPriority(accuracy.priority)
            .setMaxUpdateAgeMillis(30_000)
            .setDurationMillis(timeoutMs)
            .build()
        return try {
            withTimeoutOrNull(timeoutMs + 1_000) {
                fused.getCurrentLocation(request, cts.token).await(cts)
            }?.toFix()
        } finally {
            cts.cancel()
        }
    }

    @SuppressLint("MissingPermission") // checked by ensurePermission()
    override suspend fun lastKnownLocation(): LocationFix? {
        ensurePermission()
        return fused.lastLocation.await()?.toFix()
    }

    @SuppressLint("MissingPermission") // checked by ensurePermission()
    override fun locationUpdates(
        intervalMs: Long,
        minDistanceMeters: Float,
        accuracy: LocationAccuracy,
    ): Flow<LocationFix> = callbackFlow {
        ensurePermission()
        val request = LocationRequest.Builder(accuracy.priority, intervalMs)
            .setMinUpdateIntervalMillis(intervalMs / 2)
            .setMinUpdateDistanceMeters(minDistanceMeters)
            .setWaitForAccurateLocation(false)
            .build()
        val callback = object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
                result.locations.forEach { trySend(it.toFix()) }
            }
        }
        fused.requestLocationUpdates(request, callback, Looper.getMainLooper()).await()
        awaitClose { fused.removeLocationUpdates(callback) }
    }

    private fun ensurePermission() {
        if (!LocationPermissions.hasAny(context)) throw LocationPermissionMissingException()
    }
}

internal fun Location.toFix() = LocationFix(
    point = GeoPoint(latitude, longitude),
    accuracyMeters = if (hasAccuracy()) accuracy else null,
    bearingDegrees = if (hasBearing()) bearing else null,
    speedMetersPerSecond = if (hasSpeed()) speed else null,
    timeMillis = time,
)

/** True when the fix came from a mock provider (developer option / spoofing apps). */
@Suppress("DEPRECATION")
fun Location.isMockLocation(): Boolean =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) isMock else isFromMockProvider
