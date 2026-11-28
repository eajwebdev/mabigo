package ph.mabinay.mabigo.data

import android.content.Context
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.flow.Flow
import ph.mabinay.mabigo.core.location.GpsCheckResult
import ph.mabinay.mabigo.core.location.GpsSettings
import ph.mabinay.mabigo.core.location.LocationAccuracy
import ph.mabinay.mabigo.core.location.LocationClient
import ph.mabinay.mabigo.core.location.LocationPermissionStatus
import ph.mabinay.mabigo.core.location.LocationPermissions
import ph.mabinay.mabigo.core.model.LocationFix
import javax.inject.Inject
import javax.inject.Singleton

/** What the passenger screens need from location services (faked in ViewModel tests). */
interface LocationAccess {
    fun permission(): LocationPermissionStatus
    val gpsEnabled: Flow<Boolean>
    suspend fun checkGps(): GpsCheckResult
    suspend fun current(): LocationFix?
    /** SOS: a fresh fix within a few seconds, else the last known one. */
    suspend fun quickFix(): LocationFix? = current()
    /** Passenger app only needs coarse updates while the Home screen is visible. */
    fun updates(): Flow<LocationFix>
}

@Singleton
class DefaultLocationAccess @Inject constructor(
    @ApplicationContext private val context: Context,
    private val client: LocationClient,
    private val gps: GpsSettings,
) : LocationAccess {
    override fun permission() = LocationPermissions.status(context)
    override val gpsEnabled: Flow<Boolean> = gps.locationEnabled
    override suspend fun checkGps() = gps.check()
    override suspend fun current(): LocationFix? = runCatching { client.currentLocation(LocationAccuracy.High) }.getOrNull()
    override suspend fun quickFix(): LocationFix? =
        runCatching { client.currentLocation(LocationAccuracy.High, 4_000) }.getOrNull() ?: runCatching { client.lastKnownLocation() }.getOrNull()
    override fun updates(): Flow<LocationFix> = client.locationUpdates(intervalMs = 10_000, minDistanceMeters = 10f)
}

@Module
@InstallIn(SingletonComponent::class)
abstract class LocationAccessModule {
    @Binds abstract fun bind(impl: DefaultLocationAccess): LocationAccess
}
