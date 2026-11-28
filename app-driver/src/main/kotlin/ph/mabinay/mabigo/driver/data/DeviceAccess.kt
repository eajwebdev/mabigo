package ph.mabinay.mabigo.driver.data

import android.content.Context
import android.os.Build
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.flow.Flow
import ph.mabinay.mabigo.core.location.GpsCheckResult
import ph.mabinay.mabigo.core.location.GpsSettings
import ph.mabinay.mabigo.core.location.LocationPermissionStatus
import ph.mabinay.mabigo.core.location.LocationPermissions
import javax.inject.Inject
import javax.inject.Singleton

/** Permissions + GPS state behind an interface so ViewModels can be tested on the JVM. */
interface DeviceAccess {
    fun locationPermission(): LocationPermissionStatus
    /** Background location exists from Android 10; below that the foreground service is enough. */
    fun needsBackgroundLocation(): Boolean
    fun hasBackgroundLocation(): Boolean
    val gpsEnabled: Flow<Boolean>
    suspend fun checkGps(): GpsCheckResult
}

@Singleton
class AndroidDeviceAccess @Inject constructor(
    @ApplicationContext private val context: Context,
    private val gps: GpsSettings,
) : DeviceAccess {
    override fun locationPermission() = LocationPermissions.status(context)
    override fun needsBackgroundLocation() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
    override fun hasBackgroundLocation() = LocationPermissions.hasBackground(context)
    override val gpsEnabled: Flow<Boolean> = gps.locationEnabled
    override suspend fun checkGps() = gps.check()
}

@Module
@InstallIn(SingletonComponent::class)
abstract class DeviceAccessModule {
    @Binds abstract fun bind(impl: AndroidDeviceAccess): DeviceAccess
}
