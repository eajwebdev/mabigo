package ph.mabinay.mabigo.core.location

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.location.LocationManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.core.content.getSystemService
import androidx.core.location.LocationManagerCompat
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.ResolvableApiException
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationSettingsRequest
import com.google.android.gms.location.SettingsClient
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

/** Outcome of [GpsSettings.check]. */
sealed interface GpsCheckResult {
    data object Enabled : GpsCheckResult

    /** GPS is off but Google Play services can show the one-tap "Turn on" dialog. */
    data class Resolvable(val request: IntentSenderRequest) : GpsCheckResult

    /** Cannot be fixed in-app (e.g. airplane mode, no GPS hardware): open system settings. */
    data object Unavailable : GpsCheckResult
}

/** GPS on/off detection + the SettingsClient resolution dialog. */
@Singleton
class GpsSettings @Inject constructor(
    @ApplicationContext private val context: Context,
    private val settingsClient: SettingsClient,
) {
    fun isLocationEnabled(): Boolean =
        context.getSystemService<LocationManager>()?.let { LocationManagerCompat.isLocationEnabled(it) } ?: false

    /** The GPS chip is on: good enough outdoors even without Google's optional "Location Accuracy". */
    fun isGpsOn(): Boolean = context.isGpsOn()

    /** Emits whenever the user toggles location in quick settings. */
    val locationEnabled: Flow<Boolean> = callbackFlow {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                trySend(isLocationEnabled())
            }
        }
        ContextCompat.registerReceiver(
            context,
            receiver,
            IntentFilter(LocationManager.PROVIDERS_CHANGED_ACTION),
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        trySend(isLocationEnabled())
        awaitClose { context.unregisterReceiver(receiver) }
    }.distinctUntilChanged()

    /** Asks Play services whether high-accuracy location is available. */
    suspend fun check(accuracy: LocationAccuracy = LocationAccuracy.High): GpsCheckResult {
        val request = LocationSettingsRequest.Builder()
            .addLocationRequest(LocationRequest.Builder(accuracy.priority, 10_000).build())
            .setAlwaysShow(true)
            .build()
        return try {
            settingsClient.checkLocationSettings(request).await()
            GpsCheckResult.Enabled
        } catch (e: ResolvableApiException) {
            GpsCheckResult.Resolvable(IntentSenderRequest.Builder(e.resolution).build())
        } catch (_: ApiException) {
            if (isGpsOn()) GpsCheckResult.Enabled else GpsCheckResult.Unavailable
        }
    }

    fun locationSourceSettingsIntent(): Intent =
        Intent(android.provider.Settings.ACTION_LOCATION_SOURCE_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
}

/**
 * Compose helper for the "Turn on" button of GpsOffBanner:
 * ```
 * val launchGps = rememberGpsResolutionLauncher { enabled -> ... }
 * when (val r = gpsSettings.check()) { is GpsCheckResult.Resolvable -> launchGps(r.request) ... }
 * ```
 */
@Composable
fun rememberGpsResolutionLauncher(onResult: (enabled: Boolean) -> Unit): (IntentSenderRequest) -> Unit {
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
        // "No thanks" to Location Accuracy is fine as long as GPS itself is on.
        onResult(result.resultCode == android.app.Activity.RESULT_OK || context.isGpsOn())
    }
    return { request -> launcher.launch(request) }
}

private fun Context.isGpsOn(): Boolean =
    getSystemService<LocationManager>()?.let { runCatching { it.isProviderEnabled(LocationManager.GPS_PROVIDER) }.getOrDefault(false) } ?: false
