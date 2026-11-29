package ph.mabinay.mabigo.core.map

import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.annotation.DrawableRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import com.google.android.gms.maps.model.BitmapDescriptor
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.google.android.gms.maps.model.LatLng
import ph.mabinay.mabigo.core.model.GeoPoint

fun GeoPoint.toLatLng() = LatLng(latitude, longitude)

fun LatLng.toGeoPoint() = GeoPoint(latitude, longitude)

/**
 * Turns a (solid-colour) vector drawable into a marker icon. Call only inside GoogleMap content,
 * where the Maps SDK is initialised. Marker drawables avoid gradients so they work on API 23.
 */
fun vectorToBitmapDescriptor(context: Context, @DrawableRes id: Int): BitmapDescriptor? {
    val drawable = ContextCompat.getDrawable(context, id) ?: return null
    val w = drawable.intrinsicWidth.coerceAtLeast(1)
    val h = drawable.intrinsicHeight.coerceAtLeast(1)
    val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    drawable.setBounds(0, 0, w, h)
    drawable.draw(Canvas(bitmap))
    return BitmapDescriptorFactory.fromBitmap(bitmap)
}

@Composable
fun rememberMapIcon(@DrawableRes id: Int): BitmapDescriptor? {
    val context = LocalContext.current
    return remember(id) { vectorToBitmapDescriptor(context, id) }
}

/** Whether the app manifest carries a non-empty Google Maps key (MAPS_API_KEY in local.properties). */
object MapsApiKey {
    private const val META = "com.google.android.geo.API_KEY"

    fun isConfigured(context: Context): Boolean = try {
        @Suppress("DEPRECATION")
        val info = context.packageManager.getApplicationInfo(context.packageName, PackageManager.GET_META_DATA)
        val key = info.metaData?.getString(META)
        !key.isNullOrBlank() && key != PLACEHOLDER
    } catch (_: PackageManager.NameNotFoundException) {
        false
    }

    /** Value the apps use when MAPS_API_KEY is empty, so the Maps SDK does not crash on start. */
    const val PLACEHOLDER = "MAPS_API_KEY_NOT_SET"
}
