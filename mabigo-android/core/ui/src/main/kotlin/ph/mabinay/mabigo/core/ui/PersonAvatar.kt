package ph.mabinay.mabigo.core.ui

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.ImageLoader
import coil3.compose.SubcomposeAsyncImage
import coil3.disk.DiskCache
import coil3.disk.directory
import coil3.memory.MemoryCache
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import coil3.request.ImageRequest
import coil3.request.crossfade
import okhttp3.OkHttpClient
import ph.mabinay.mabigo.core.designsystem.theme.MabiColors

/**
 * Coil setup for cheap phones: small memory cache (10% of the app heap),
 * 20 MB disk cache, images decoded at the size they are shown.
 * Each app's Application implements coil3.SingletonImageLoader.Factory with this.
 */
object MabiImageLoader {
    fun create(context: Context, okHttpClient: OkHttpClient): ImageLoader = ImageLoader.Builder(context)
        .components { add(OkHttpNetworkFetcherFactory(callFactory = { okHttpClient })) }
        .memoryCache { MemoryCache.Builder().maxSizePercent(context, 0.10).build() }
        .diskCache { DiskCache.Builder().directory(context.cacheDir.resolve("images")).maxSizeBytes(20L * 1024 * 1024).build() }
        .crossfade(true)
        .build()
}

/** Round-cornered person photo (driver photo_url) with initials while loading or when missing. */
@Composable
fun PersonAvatar(photoUrl: String?, name: String?, modifier: Modifier = Modifier, size: Dp = 52.dp) {
    val shape = RoundedCornerShape(size / 4)
    val initials: @Composable () -> Unit = {
        Box(Modifier.size(size).background(MabiColors.DeepNavy, shape), contentAlignment = Alignment.Center) {
            Text(initials(name), style = MaterialTheme.typography.titleMedium, color = MabiColors.White)
        }
    }
    if (photoUrl.isNullOrBlank() || LocalInspectionMode.current) {
        Box(modifier) { initials() }
        return
    }
    val px = with(LocalDensity.current) { size.roundToPx() }
    SubcomposeAsyncImage(
        model = ImageRequest.Builder(LocalContext.current).data(photoUrl).size(px, px).build(),
        contentDescription = name,
        contentScale = ContentScale.Crop,
        loading = { initials() },
        error = { initials() },
        modifier = modifier.size(size).clip(shape),
    )
}

fun initials(name: String?): String =
    name.orEmpty().split(' ').filter { it.isNotBlank() }.take(2).joinToString("") { it.first().uppercase() }.ifBlank { "?" }
