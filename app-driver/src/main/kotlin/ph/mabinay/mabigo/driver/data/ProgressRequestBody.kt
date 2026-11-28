package ph.mabinay.mabigo.driver.data

import okhttp3.MediaType
import okhttp3.RequestBody
import okio.BufferedSink
import okio.source
import java.io.File

/** Uploads a file while reporting progress 0..1 (photo upload progress bar). */
class ProgressRequestBody(
    private val file: File,
    private val type: MediaType,
    private val onProgress: (Float) -> Unit,
) : RequestBody() {
    override fun contentType() = type
    override fun contentLength() = file.length()

    override fun writeTo(sink: BufferedSink) {
        val total = contentLength().coerceAtLeast(1)
        var sent = 0L
        file.source().use { source ->
            val buffer = okio.Buffer()
            while (true) {
                val read = source.read(buffer, 8_192)
                if (read == -1L) break
                sink.write(buffer, read)
                sent += read
                onProgress((sent.toFloat() / total).coerceIn(0f, 1f))
            }
        }
    }
}
