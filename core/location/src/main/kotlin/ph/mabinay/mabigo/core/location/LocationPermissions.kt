package ph.mabinay.mabigo.core.location

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat

/** Result of checking location permission. */
enum class LocationPermissionStatus {
    /** ACCESS_FINE_LOCATION granted. */
    Precise,

    /** Only ACCESS_COARSE_LOCATION (Android 12+ "approximate"). Pickup pin will be rough. */
    Approximate,
    Denied,
}

/**
 * Permission helpers that behave the same on API 23 (runtime permissions start) through 35+.
 * Background location (driver, API 29+) and notifications (API 33+) are separate on purpose:
 * they must be asked later, after an in-app explanation.
 */
object LocationPermissions {
    /** Ask both: Android 12+ shows the precise/approximate choice. */
    val FOREGROUND = arrayOf(
        Manifest.permission.ACCESS_FINE_LOCATION,
        Manifest.permission.ACCESS_COARSE_LOCATION,
    )

    fun status(context: Context): LocationPermissionStatus = when {
        granted(context, Manifest.permission.ACCESS_FINE_LOCATION) -> LocationPermissionStatus.Precise
        granted(context, Manifest.permission.ACCESS_COARSE_LOCATION) -> LocationPermissionStatus.Approximate
        else -> LocationPermissionStatus.Denied
    }

    fun hasAny(context: Context) = status(context) != LocationPermissionStatus.Denied

    fun hasPrecise(context: Context) = status(context) == LocationPermissionStatus.Precise

    /** Driver app only: ACCESS_BACKGROUND_LOCATION exists from API 29; below that foreground is enough. */
    fun backgroundPermissionOrNull(): String? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) Manifest.permission.ACCESS_BACKGROUND_LOCATION else null

    fun hasBackground(context: Context): Boolean =
        backgroundPermissionOrNull()?.let { granted(context, it) } ?: hasAny(context)

    /** POST_NOTIFICATIONS is a runtime permission from API 33. */
    fun notificationPermissionOrNull(): String? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) Manifest.permission.POST_NOTIFICATIONS else null

    /** True when we should explain before asking again (user denied once). */
    fun shouldShowRationale(activity: Activity): Boolean =
        FOREGROUND.any { ActivityCompat.shouldShowRequestPermissionRationale(activity, it) }

    /** Opens this app's system settings page (for "Don't ask again" denials). */
    fun appSettingsIntent(context: Context): Intent =
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    private fun granted(context: Context, permission: String) =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
}

/** State holder returned by [rememberLocationPermissionRequester]. */
class LocationPermissionRequester internal constructor(
    initial: LocationPermissionStatus,
    private val launch: () -> Unit,
) {
    var status by mutableStateOf(initial)
        internal set

    /** Shows the system dialog (asks FINE + COARSE together). */
    fun request() = launch()
}

/**
 * Compose helper: `val perm = rememberLocationPermissionRequester { status -> ... }` then
 * `perm.request()` from a button after showing the friendly explanation.
 */
@Composable
fun rememberLocationPermissionRequester(
    onResult: (LocationPermissionStatus) -> Unit = {},
): LocationPermissionRequester {
    val context = LocalContext.current
    val launchHolder = remember { arrayOfNulls<() -> Unit>(1) }
    val requester = remember {
        LocationPermissionRequester(LocationPermissions.status(context)) { launchHolder[0]?.invoke() }
    }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        val status = LocationPermissions.status(context)
        requester.status = status
        onResult(status)
    }
    launchHolder[0] = { launcher.launch(LocationPermissions.FOREGROUND) }
    return requester
}
