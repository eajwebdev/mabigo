package ph.mabinay.mabigo.driver.ui.photo

import android.Manifest
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.exifinterface.media.ExifInterface
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ph.mabinay.mabigo.core.ui.AutoOfflineBanner
import ph.mabinay.mabigo.core.designsystem.R as DsR
import ph.mabinay.mabigo.core.designsystem.component.MabiButton
import ph.mabinay.mabigo.core.designsystem.component.MabiButtonStyle
import ph.mabinay.mabigo.core.designsystem.theme.MabiColors
import ph.mabinay.mabigo.core.designsystem.theme.MabiGoTheme
import ph.mabinay.mabigo.core.network.ApiResult
import ph.mabinay.mabigo.core.ui.ScreenHeader
import ph.mabinay.mabigo.core.ui.UiText
import ph.mabinay.mabigo.core.ui.toUiText
import ph.mabinay.mabigo.driver.R
import ph.mabinay.mabigo.driver.data.DriverAccount
import ph.mabinay.mabigo.driver.domain.PhotoSizing
import ph.mabinay.mabigo.driver.ui.common.documentFrameRatio
import ph.mabinay.mabigo.driver.ui.common.documentGuideRes
import ph.mabinay.mabigo.driver.ui.common.documentLabelRes
import java.io.File
import java.io.FileOutputStream
import javax.inject.Inject

/** Shrinks a camera/gallery photo: longest side <= 1600 px, upright (EXIF), JPEG 80. */
object PhotoCompressor {
    fun compress(context: Context, source: Uri, out: File): File {
        val resolver = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(source)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        require(bounds.outWidth > 0 && bounds.outHeight > 0) { "Not an image" }
        val opts = BitmapFactory.Options().apply { inSampleSize = PhotoSizing.sampleSize(bounds.outWidth, bounds.outHeight) }
        var bitmap = resolver.openInputStream(source)?.use { BitmapFactory.decodeStream(it, null, opts) } ?: error("Cannot decode")
        val rotation = resolver.openInputStream(source)?.use { ExifInterface(it).rotationDegrees } ?: 0
        val (w, h) = PhotoSizing.target(bitmap.width, bitmap.height)
        val matrix = Matrix().apply {
            postScale(w.toFloat() / bitmap.width, h.toFloat() / bitmap.height)
            if (rotation != 0) postRotate(rotation.toFloat())
        }
        val scaled = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        if (scaled !== bitmap) bitmap.recycle()
        bitmap = scaled
        FileOutputStream(out).use { bitmap.compress(Bitmap.CompressFormat.JPEG, PhotoSizing.JPEG_QUALITY, it) }
        bitmap.recycle()
        return out
    }

    /** Small preview without loading the full photo into memory. */
    fun preview(context: Context, uri: Uri, max: Int = 900): Bitmap? = runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        val opts = BitmapFactory.Options().apply { inSampleSize = PhotoSizing.sampleSize(bounds.outWidth, bounds.outHeight, max) }
        val bmp = context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) } ?: return null
        val rotation = context.contentResolver.openInputStream(uri)?.use { ExifInterface(it).rotationDegrees } ?: 0
        if (rotation == 0) bmp else Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, Matrix().apply { postRotate(rotation.toFloat()) }, true)
    }.getOrNull()
}

data class PhotoUiState(
    val type: String,
    val photo: Uri? = null,
    val uploading: Boolean = false,
    val progress: Float = 0f,
    val error: UiText? = null,
    val done: Boolean = false,
)

@HiltViewModel
class PhotoCaptureViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    @ApplicationContext private val context: Context,
    private val account: DriverAccount,
) : ViewModel() {
    private val type: String = checkNotNull(savedStateHandle.get<String>(ARG_TYPE))
    private val _uiState = MutableStateFlow(PhotoUiState(type))
    val uiState: StateFlow<PhotoUiState> = _uiState.asStateFlow()

    /** Camera target (FileProvider: cache/photos). */
    fun newCaptureUri(): Uri {
        val dir = File(context.cacheDir, "photos").apply { mkdirs() }
        val file = File(dir, "capture-$type-${System.currentTimeMillis()}.jpg")
        return FileProvider.getUriForFile(context, "${context.packageName}.files", file)
    }

    fun onPhoto(uri: Uri?) { if (uri != null) _uiState.update { it.copy(photo = uri, error = null) } }

    fun retake() = _uiState.update { it.copy(photo = null, error = null, progress = 0f) }

    fun upload() {
        val uri = _uiState.value.photo ?: return
        _uiState.update { it.copy(uploading = true, error = null, progress = 0f) }
        viewModelScope.launch {
            val file = runCatching {
                withContext(Dispatchers.Default) { PhotoCompressor.compress(context, uri, File(context.cacheDir, "upload-$type.jpg")) }
            }.getOrElse {
                _uiState.update { s -> s.copy(uploading = false, error = UiText.Res(R.string.photo_error_read)) }
                return@launch
            }
            when (val r = account.uploadDocument(type, file) { p -> _uiState.update { it.copy(progress = p) } }) {
                is ApiResult.Success -> _uiState.update { it.copy(uploading = false, done = true) }
                is ApiResult.Failure -> _uiState.update { it.copy(uploading = false, error = r.error.toUiText()) }
            }
        }
    }

    companion object {
        const val ARG_TYPE = "type"
    }
}

@Composable
fun PhotoCaptureRoute(onBack: () -> Unit, viewModel: PhotoCaptureViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    LaunchedEffect(state.done) { if (state.done) onBack() }
    val pending = remember { arrayOfNulls<Uri>(1) }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok -> if (ok) viewModel.onPhoto(pending[0]) }
    val cameraPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) viewModel.newCaptureUri().also { pending[0] = it; camera.launch(it) }
    }
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { viewModel.onPhoto(it) }
    val preview = remember(state.photo) { state.photo?.let { PhotoCompressor.preview(context, it) } }
    PhotoCaptureScreen(
        state = state,
        preview = preview,
        onBack = onBack,
        onCamera = { cameraPermission.launch(Manifest.permission.CAMERA) },
        onGallery = { gallery.launch("image/*") },
        onRetake = viewModel::retake,
        onUse = viewModel::upload,
    )
}

@Composable
fun PhotoCaptureScreen(
    state: PhotoUiState,
    preview: Bitmap?,
    onBack: () -> Unit,
    onCamera: () -> Unit,
    onGallery: () -> Unit,
    onRetake: () -> Unit,
    onUse: () -> Unit,
) {
    Column(Modifier.fillMaxSize().background(MabiColors.Background)) {
        ScreenHeader(stringResource(documentLabelRes(state.type)), onBack)
        AutoOfflineBanner(modifier = Modifier.padding(horizontal = 16.dp))
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(stringResource(documentGuideRes(state.type)), style = MaterialTheme.typography.bodyMedium, color = MabiColors.Ink)
            // On-screen guide frame (over the photo once taken).
            Box(Modifier.fillMaxWidth().aspectRatio(0.75f).clip(RoundedCornerShape(18.dp)).background(MabiColors.Navy), contentAlignment = Alignment.Center) {
                if (preview != null) Image(preview.asImageBitmap(), stringResource(R.string.photo_preview_cd), contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                GuideFrame(documentFrameRatio(state.type))
                if (preview == null) Text(stringResource(R.string.photo_frame_hint), color = MabiColors.Muted, style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.align(Alignment.BottomCenter).padding(12.dp))
            }
            if (state.uploading) {
                Text(stringResource(R.string.photo_uploading, (state.progress * 100).toInt()), style = MaterialTheme.typography.labelLarge, color = MabiColors.Navy)
                LinearProgressIndicator(progress = { state.progress }, color = MabiColors.Pink, trackColor = MabiColors.Line, modifier = Modifier.fillMaxWidth())
            }
            state.error?.let {
                Text(it.asString(), style = MaterialTheme.typography.bodyMedium, color = MabiColors.Danger,
                    modifier = Modifier.fillMaxWidth().background(MabiColors.DangerTint, RoundedCornerShape(12.dp)).padding(12.dp))
            }
        }
        Column(Modifier.padding(16.dp).navigationBarsPadding(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (state.photo == null) {
                MabiButton(stringResource(R.string.photo_take), onClick = onCamera, leadingIcon = DsR.drawable.ic_mabi_add, modifier = Modifier.fillMaxWidth())
                MabiButton(stringResource(R.string.photo_gallery), onClick = onGallery, style = MabiButtonStyle.Ghost, modifier = Modifier.fillMaxWidth())
            } else {
                MabiButton(
                    stringResource(if (state.error != null) R.string.photo_retry else R.string.photo_use),
                    onClick = onUse, loading = state.uploading, modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MabiButton(stringResource(R.string.photo_retake), onClick = onRetake, enabled = !state.uploading, style = MabiButtonStyle.Ghost, modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

/** Dimmed outside + white corner-rounded frame showing where the license/face/vehicle should be. */
@Composable
private fun GuideFrame(ratio: Float) {
    Canvas(Modifier.fillMaxSize()) {
        val w = size.width * 0.86f
        val h = (w / ratio).coerceAtMost(size.height * 0.8f)
        val topLeft = Offset((size.width - w) / 2, (size.height - h) / 2)
        drawRoundRect(color = MabiColors.White, topLeft = topLeft, size = Size(w, h), cornerRadius = CornerRadius(24f), style = Stroke(width = 6f))
    }
}

@Preview(widthDp = 360, heightDp = 720)
@Composable
private fun PhotoPreview() {
    MabiGoTheme { PhotoCaptureScreen(PhotoUiState("license_front"), null, {}, {}, {}, {}, {}) }
}
