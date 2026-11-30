package com.vexel.studio.media

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import com.vexel.studio.domain.model.AudioTrackConfig
import com.vexel.studio.domain.model.MediaClip
import com.vexel.studio.domain.model.MediaType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class MediaMetadataHelper(private val context: Context) {

    fun takePersistableReadPermission(uri: Uri) {
        runCatching {
            context.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        }
    }

    fun getDisplayName(uri: Uri): String {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) {
                        val name = cursor.getString(idx)
                        if (!name.isNullOrBlank()) return name
                    }
                }
            }
        return uri.lastPathSegment ?: "Untitled Media"
    }

    suspend fun extractVideoClip(uri: Uri): Result<MediaClip> = withContext(Dispatchers.IO) {
        runCatching {
            takePersistableReadPermission(uri)
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(context, uri)
                val durationMs = retriever.extractMetadata(
                    MediaMetadataRetriever.METADATA_KEY_DURATION
                )?.toLongOrNull() ?: 0L
                require(durationMs > 0L) {
                    "Unable to read video duration. The file may be corrupted or unsupported."
                }
                val width = retriever.extractMetadata(
                    MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH
                )?.toIntOrNull() ?: 1080
                val height = retriever.extractMetadata(
                    MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT
                )?.toIntOrNull() ?: 1920
                val rotation = retriever.extractMetadata(
                    MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION
                )?.toIntOrNull() ?: 0
                val fps = extractVideoFps(uri) ?: 30f

                MediaClip(
                    uriString = uri.toString(),
                    mediaType = MediaType.VIDEO,
                    displayName = getDisplayName(uri),
                    durationMs = durationMs,
                    trimStartMs = 0L,
                    trimEndMs = durationMs,
                    width = width,
                    height = height,
                    fps = fps,
                    rotationDegrees = rotation
                )
            } finally {
                runCatching { retriever.release() }
            }
        }
    }

    suspend fun extractImageClip(uri: Uri, defaultDurationMs: Long = 5000L): Result<MediaClip> =
        withContext(Dispatchers.IO) {
            runCatching {
                takePersistableReadPermission(uri)
                val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, options)
                }
                require(options.outWidth > 0 && options.outHeight > 0) {
                    "Unsupported or unreadable image file."
                }
                MediaClip(
                    uriString = uri.toString(),
                    mediaType = MediaType.IMAGE,
                    displayName = getDisplayName(uri),
                    durationMs = defaultDurationMs,
                    trimStartMs = 0L,
                    trimEndMs = defaultDurationMs,
                    width = options.outWidth,
                    height = options.outHeight,
                    fps = 30f,
                    rotationDegrees = 0
                )
            }
        }

    suspend fun extractAudioConfig(uri: Uri): Result<AudioTrackConfig> =
        withContext(Dispatchers.IO) {
            runCatching {
                takePersistableReadPermission(uri)
                val retriever = MediaMetadataRetriever()
                try {
                    retriever.setDataSource(context, uri)
                    val durationMs = retriever.extractMetadata(
                        MediaMetadataRetriever.METADATA_KEY_DURATION
                    )?.toLongOrNull() ?: 0L
                    require(durationMs > 0L) {
                        "Unable to read audio duration. Please select a valid MP3, WAV, or AAC file."
                    }
                    AudioTrackConfig(
                        uriString = uri.toString(),
                        displayName = getDisplayName(uri),
                        durationMs = durationMs,
                        trimStartMs = 0L,
                        trimEndMs = durationMs,
                        volume = 1.0f
                    )
                } finally {
                    runCatching { retriever.release() }
                }
            }
        }

    suspend fun extractVideoThumbnail(uriString: String): Bitmap? = withContext(Dispatchers.IO) {
        runCatching {
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(context, Uri.parse(uriString))
                retriever.getFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
            } finally {
                runCatching { retriever.release() }
            }
        }.getOrNull()
    }

    private fun extractVideoFps(uri: Uri): Float? {
        val extractor = MediaExtractor()
        return try {
            extractor.setDataSource(context, uri, null)
            for (i in 0 until extractor.trackCount) {
                val format = extractor.getTrackFormat(i)
                val mime = format.getString(MediaFormat.KEY_MIME) ?: continue
                if (mime.startsWith("video/") && format.containsKey(MediaFormat.KEY_FRAME_RATE)) {
                    return format.getInteger(MediaFormat.KEY_FRAME_RATE).toFloat()
                }
            }
            null
        } catch (_: Throwable) {
            null
        } finally {
            runCatching { extractor.release() }
        }
    }
}
