package com.example.data.chat

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import com.example.domain.model.ChatAttachment
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.util.UUID

/**
 * Loads user-picked attachments via zero-permission SAF/OpenDocument URIs,
 * enforcing size caps and decoding downsampled bitmaps for multimodal AI requests.
 */
object ChatAttachmentLoader {
    const val MAX_IMAGE_BYTES = 18L * 1024L * 1024L // Safety margin below Gemini 20MB inline limit
    const val MAX_PDF_BYTES = 10L * 1024L * 1024L
    const val MAX_TEXT_BYTES = 120_000L
    const val MAX_IMAGE_DIMENSION = 1280

    private val textExtensions = setOf(
        "kt", "kts", "java", "py", "ts", "tsx", "js", "jsx", "html", "htm",
        "css", "scss", "json", "xml", "yaml", "yml", "toml", "md", "txt",
        "csv", "sql", "sh", "bash", "cs", "cpp", "cc", "cxx", "c", "h",
        "hpp", "rs", "go", "gradle", "properties", "env", "glsl", "hlsl"
    )

    suspend fun loadMetadata(context: Context, uri: Uri): Result<ChatAttachment> = withContext(Dispatchers.IO) {
        try {
            val resolver = context.contentResolver
            var displayName = uri.lastPathSegment?.substringAfterLast('/') ?: "attachment"
            var sizeBytes = 0L

            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (nameIdx >= 0 && !cursor.isNull(nameIdx)) {
                        displayName = cursor.getString(nameIdx).ifBlank { displayName }
                    }
                    if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                        sizeBytes = cursor.getLong(sizeIdx)
                    }
                }
            }

            val rawMime = resolver.getType(uri)?.lowercase().orEmpty()
            val ext = displayName.substringAfterLast('.', "").lowercase()
            val isImage = rawMime.startsWith("image/") || ext in setOf("png", "jpg", "jpeg", "webp")
            val isPdf = rawMime == "application/pdf" || ext == "pdf"
            val isText = rawMime.startsWith("text/") ||
                rawMime in setOf("application/json", "application/xml", "application/javascript", "application/x-yaml") ||
                ext in textExtensions

            when {
                isImage -> {
                    if (sizeBytes > MAX_IMAGE_BYTES) {
                        return@withContext Result.failure(
                            IllegalArgumentException("Image '$displayName' exceeds 18 MB limit.")
                        )
                    }
                    Result.success(
                        ChatAttachment(
                            id = UUID.randomUUID().toString(),
                            uriString = uri.toString(),
                            displayName = displayName,
                            mimeType = rawMime.ifBlank { "image/jpeg" },
                            sizeBytes = sizeBytes,
                            isImage = true
                        )
                    )
                }

                isPdf -> {
                    if (sizeBytes > MAX_PDF_BYTES) {
                        return@withContext Result.failure(
                            IllegalArgumentException("PDF '$displayName' exceeds 10 MB inline limit.")
                        )
                    }
                    Result.success(
                        ChatAttachment(
                            id = UUID.randomUUID().toString(),
                            uriString = uri.toString(),
                            displayName = displayName,
                            mimeType = "application/pdf",
                            sizeBytes = sizeBytes,
                            isImage = false,
                            isPdf = true
                        )
                    )
                }

                isText -> {
                    val bytes = resolver.openInputStream(uri)?.use { stream ->
                        readBounded(stream.readBytesBounded(MAX_TEXT_BYTES.toInt() + 1))
                    } ?: return@withContext Result.failure(IllegalStateException("Could not open '$displayName'."))
                    val truncated = bytes.size > MAX_TEXT_BYTES
                    val text = bytes.copyOf(bytes.size.coerceAtMost(MAX_TEXT_BYTES.toInt()))
                        .toString(Charsets.UTF_8)
                    val finalContent = if (truncated) "$text\n\n[...truncated at 120 KB]" else text
                    Result.success(
                        ChatAttachment(
                            id = UUID.randomUUID().toString(),
                            uriString = uri.toString(),
                            displayName = displayName,
                            mimeType = rawMime.ifBlank { "text/plain" },
                            sizeBytes = sizeBytes.takeIf { it > 0L } ?: bytes.size.toLong(),
                            isImage = false,
                            textContent = finalContent
                        )
                    )
                }

                else -> Result.failure(
                    IllegalArgumentException("Unsupported file type for '$displayName'. Attach code, text, JSON, XML, PDF, or images.")
                )
            }
        } catch (e: Exception) {
            Result.failure(IllegalStateException("Failed to read attachment: ${e.localizedMessage ?: "unknown error"}", e))
        }
    }

    suspend fun loadDownsampledBitmap(context: Context, uriString: String): Bitmap? = withContext(Dispatchers.IO) {
        try {
            val uri = Uri.parse(uriString)
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, boundsOpts)
            }
            var sampleSize = 1
            val maxDim = maxOf(boundsOpts.outWidth, boundsOpts.outHeight)
            while (maxDim / sampleSize > MAX_IMAGE_DIMENSION) {
                sampleSize *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            }
        } catch (_: Exception) {
            null
        }
    }

    suspend fun loadInlineBytes(context: Context, uriString: String, maxBytes: Long): ByteArray? =
        withContext(Dispatchers.IO) {
            try {
                val uri = Uri.parse(uriString)
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    val out = ByteArrayOutputStream()
                    val buf = ByteArray(8192)
                    var total = 0L
                    while (true) {
                        val read = stream.read(buf)
                        if (read <= 0) break
                        total += read
                        if (total > maxBytes) return@withContext null
                        out.write(buf, 0, read)
                    }
                    out.toByteArray()
                }
            } catch (_: Exception) {
                null
            }
        }

    private fun readBounded(bytes: ByteArray): ByteArray = bytes

    private fun java.io.InputStream.readBytesBounded(limit: Int): ByteArray {
        val out = ByteArrayOutputStream()
        val buf = ByteArray(8192)
        var total = 0
        while (total < limit) {
            val toRead = minOf(buf.size, limit - total)
            val read = read(buf, 0, toRead)
            if (read <= 0) break
            out.write(buf, 0, read)
            total += read
        }
        return out.toByteArray()
    }
}
