package ph.mabinay.mabigo.core.map

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.annotation.DrawableRes
import androidx.core.content.ContextCompat
import org.maplibre.android.geometry.LatLng
import ph.mabinay.mabigo.core.model.GeoPoint

internal fun GeoPoint.toLatLng() = LatLng(latitude, longitude)

internal fun LatLng.toGeoPoint() = GeoPoint(latitude, longitude)

/** Turns a (solid-colour) vector drawable into a marker image; no gradients so it works on API 23. */
internal fun vectorToBitmap(context: Context, @DrawableRes id: Int): Bitmap {
    val drawable = requireNotNull(ContextCompat.getDrawable(context, id))
    val bitmap = Bitmap.createBitmap(drawable.intrinsicWidth.coerceAtLeast(1), drawable.intrinsicHeight.coerceAtLeast(1), Bitmap.Config.ARGB_8888)
    bitmap.density = context.resources.displayMetrics.densityDpi
    drawable.setBounds(0, 0, bitmap.width, bitmap.height)
    drawable.draw(Canvas(bitmap))
    return bitmap
}
