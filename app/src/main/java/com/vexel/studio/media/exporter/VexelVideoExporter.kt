package com.vexel.studio.media.exporter

import android.content.ContentValues
import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.SurfaceTexture
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.view.Surface
import com.vexel.studio.domain.effects.EffectEvaluator
import com.vexel.studio.domain.export.ExportConfigValidator
import com.vexel.studio.domain.export.ExportValidationResult
import com.vexel.studio.domain.model.MediaType
import com.vexel.studio.domain.model.VexelProject
import com.vexel.studio.renderer.EglCore
import com.vexel.studio.renderer.VexelEffectRenderer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.coroutines.coroutineContext

data class ExportProgress(
    val progress: Float,
    val statusMessage: String
)

sealed class ExportResult {
    data class Success(val outputUri: Uri, val fileName: String) : ExportResult()
    data class Error(val message: String) : ExportResult()
    data object Cancelled : ExportResult()
}

class VexelVideoExporter(private val context: Context) {

    suspend fun exportProject(
        project: VexelProject,
        onProgress: (ExportProgress) -> Unit
    ): ExportResult = withContext(Dispatchers.Default) {
        when (val validation = ExportConfigValidator.validate(project)) {
            is ExportValidationResult.Invalid -> return@withContext ExportResult.Error(validation.reason)
            ExportValidationResult.Valid -> Unit
        }

        val clip = project.clip!!
        val settings = project.exportSettings
        val safeName = project.name.replace(Regex("[^a-zA-Z0-9_-]"), "_").ifBlank { "Vexel" }
        val fileName = "${safeName}_${System.currentTimeMillis()}.mp4"
        val tempFile = File(context.cacheDir, "export_tmp_$fileName")

        var outWidth = ExportConfigValidator.ensureEvenDimension(settings.resolution.width)
        var outHeight = ExportConfigValidator.ensureEvenDimension(settings.resolution.height)
        var outFps = settings.fps.value
        var bitrate = settings.targetBitrateBps

        var eglCore: EglCore? = null
        var encoderSurface: android.opengl.EGLSurface? = null
        var videoEncoder: MediaCodec? = null
        var muxer: MediaMuxer? = null
        var muxerStarted = false

        try {
            onProgress(ExportProgress(0.02f, "Initializing hardware video encoder..."))

            val encoderPair = createVideoEncoderWithFallback(outWidth, outHeight, outFps, bitrate)
            videoEncoder = encoderPair.first
            outWidth = encoderPair.second.first
            outHeight = encoderPair.second.second
            outFps = encoderPair.second.second

            val inputSurface = videoEncoder?.createInputSurface()
            videoEncoder?.start()

            eglCore = EglCore()
            encoderSurface = eglCore.createWindowSurface(inputSurface)
            eglCore.makeCurrent(encoderSurface)

            val effectRenderer = VexelEffectRenderer()
            val oesTexId = effectRenderer.init()

            muxer = MediaMuxer(tempFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)

            // Prepare optional audio track (external audio takes precedence, else video's audio)
            val audioUriString = project.audioTrack?.uriString
                ?: if (clip.mediaType == MediaType.VIDEO) clip.uriString else null
            val audioTrimStartMs = project.audioTrack?.trimStartMs ?: clip.trimStartMs
            val audioVolume = project.audioTrack?.volume ?: 1.0f

            val totalDurationMs = clip.effectiveDurationMs
            val frameDurationUs = 1_000_000L / outFps
            val totalFrames = ((totalDurationMs * outFps) / 1000L).coerceAtLeast(1L)

            val videoBufferInfo = MediaCodec.BufferInfo()
            var videoTrackIndex = -1
            var audioTrackIndex = -1

            // Pre-check if audio track exists so we know whether muxer waits for audio
            val hasAudioTrack = audioUriString != null && hasAudioStream(Uri.parse(audioUriString))

            // 1. Render & Encode Video Frames
            if (clip.mediaType == MediaType.IMAGE) {
                onProgress(ExportProgress(0.05f, "Loading image source..."))
                val bmp = context.contentResolver.openInputStream(Uri.parse(clip.uriString))?.use {
                    BitmapFactory.decodeStream(it)
                } ?: throw IllegalStateException("Failed to decode image for export.")
                effectRenderer.uploadImageBitmap(bmp)
                val srcW = bmp.width
                val srcH = bmp.height
                bmp.recycle()

                for (frameIdx in 0L until totalFrames) {
                    if (!coroutineContext.isActive) {
                        tempFile.delete()
                        return@withContext ExportResult.Cancelled
                    }
                    val ptsUs = frameIdx * frameDurationUs
                    val timestampMs = ptsUs / 1000L
                    val state = EffectEvaluator.evaluate(timestampMs, project.beatMarkers, project.effectParameters)

                    effectRenderer.drawImageFrame(state, srcW, srcH, outWidth, outHeight)
                    eglCore.setPresentationTime(encoderSurface, ptsUs * 1000L)
                    eglCore.swapBuffers(encoderSurface)

                    val trackIdx = drainVideoEncoder(
                        encoder = videoEncoder,
                        bufferInfo = videoBufferInfo,
                        muxer = muxer,
                        currentTrackIndex = videoTrackIndex,
                        endOfStream = false,
                        allowStartMuxer = !hasAudioTrack
                    ) { muxerStarted = true }
                    videoTrackIndex = trackIdx

                    val videoProgress = (frameIdx.toFloat() / totalFrames.toFloat()) * if (hasAudioTrack) 0.72f else 0.92f
                    onProgress(ExportProgress(0.05f + videoProgress, "Rendering frame ${frameIdx + 1} / $totalFrames"))
                }
            } else {
                // Video clip decode -> OES -> effect shader -> encoder
                renderVideoClipToEncoder(
                    clipUri = Uri.parse(clip.uriString),
                    trimStartMs = clip.trimStartMs,
                    totalDurationMs = totalDurationMs,
                    srcWidth = clip.width,
                    srcHeight = clip.height,
                    rotationDegrees = clip.rotationDegrees,
                    outWidth = outWidth,
                    outHeight = outHeight,
                    oesTexId = oesTexId,
                    effectRenderer = effectRenderer,
                    eglCore = eglCore,
                    encoderSurface = encoderSurface,
                    project = project,
                    onFrameEncoded = { currentMs ->
                        val trackIdx = drainVideoEncoder(
                            encoder = videoEncoder,
                            bufferInfo = videoBufferInfo,
                            muxer = muxer,
                            currentTrackIndex = videoTrackIndex,
                            endOfStream = false,
                            allowStartMuxer = !hasAudioTrack
                        ) { muxerStarted = true }
                        videoTrackIndex = trackIdx
                        val frac = (currentMs.toFloat() / totalDurationMs.toFloat()).coerceIn(0f, 1f)
                        val scaled = frac * if (hasAudioTrack) 0.72f else 0.92f
                        onProgress(ExportProgress(0.05f + scaled, "Rendering video (${(frac * 100).toInt()}%)"))
                    }
                )
            }

            if (!coroutineContext.isActive) {
                tempFile.delete()
                return@withContext ExportResult.Cancelled
            }

            videoEncoder?.signalEndOfInputStream()
            videoTrackIndex = drainVideoEncoder(
                encoder = videoEncoder,
                bufferInfo = videoBufferInfo,
                muxer = muxer,
                currentTrackIndex = videoTrackIndex,
                endOfStream = true,
                allowStartMuxer = !hasAudioTrack
            ) { muxerStarted = true }

            // 2. Encode & Mux Audio if present
            if (hasAudioTrack && audioUriString != null) {
                onProgress(ExportProgress(0.78f, "Encoding & syncing audio track..."))
                audioTrackIndex = encodeAndMuxAudio(
                    audioUri = Uri.parse(audioUriString),
                    trimStartMs = audioTrimStartMs,
                    maxDurationMs = totalDurationMs,
                    volume = audioVolume,
                    muxer = muxer,
                    waitForVideoTrackReady = { videoTrackIndex >= 0 },
                    onMuxerStart = { muxerStarted = true }
                )
            }

            // Ensure muxer started if audio was empty
            if (!muxerStarted && videoTrackIndex >= 0) {
                muxer?.start()
                muxerStarted = true
            }

            onProgress(ExportProgress(0.95f, "Saving MP4 to Movies/Vexel..."))
            effectRenderer.release()
            eglCore.releaseSurface(encoderSurface)
            encoderSurface = null
            eglCore.release()
            eglCore = null

            videoEncoder?.stop()
            videoEncoder?.release()
            videoEncoder = null

            if (muxerStarted) {
                muxer?.stop()
            }
            muxer?.release()
            muxer = null

            val savedUri = saveMp4ToMoviesVexel(tempFile, fileName)
            tempFile.delete()
            onProgress(ExportProgress(1.0f, "Export complete"))
            ExportResult.Success(savedUri, fileName)
        } catch (t: Throwable) {
            tempFile.delete()
            ExportResult.Error(t.message ?: "Export failed unexpectedly.")
        } finally {
            runCatching { encoderSurface?.let { eglCore?.releaseSurface(it) } }
            runCatching { eglCore?.release() }
            runCatching { videoEncoder?.stop() }
            runCatching { videoEncoder?.release() }
            runCatching { if (muxerStarted) muxer?.stop() }
            runCatching { muxer?.release() }
        }
    }

    private fun createVideoEncoderWithFallback(
        width: Int,
        height: Int,
        fps: Int,
        bitrate: Int
    ): Pair<MediaCodec, Pair<Int, Int>> {
        val configs = listOf(
            Triple(width, height, fps),
            Triple(width, height, 30),
            Triple(720, 1280, 30)
        )
        var lastError: Throwable? = null
        for ((w, h, f) in configs) {
            try {
                val format = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, w, h).apply {
                    setInteger(
                        MediaFormat.KEY_COLOR_FORMAT,
                        MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface
                    )
                    setInteger(MediaFormat.KEY_BIT_RATE, bitrate)
                    setInteger(MediaFormat.KEY_FRAME_RATE, f)
                    setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
                }
                val codec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
                codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
                return codec to (w to h)
            } catch (t: Throwable) {
                lastError = t
            }
        }
        throw IllegalStateException("Device cannot configure H.264 encoder: ${lastError?.message}")
    }

    private suspend fun renderVideoClipToEncoder(
        clipUri: Uri,
        trimStartMs: Long,
        totalDurationMs: Long,
        srcWidth: Int,
        srcHeight: Int,
        rotationDegrees: Int,
        outWidth: Int,
        outHeight: Int,
        oesTexId: Int,
        effectRenderer: VexelEffectRenderer,
        eglCore: EglCore,
        encoderSurface: android.opengl.EGLSurface,
        project: VexelProject,
        onFrameEncoded: (Long) -> Unit
    ) {
        val extractor = MediaExtractor()
        var decoder: MediaCodec? = null
        val surfaceTexture = SurfaceTexture(oesTexId)
        val decoderSurface = Surface(surfaceTexture)
        val texMatrix = FloatArray(16)
        val frameSyncLock = Object()
        var frameAvailable = false

        surfaceTexture.setOnFrameAvailableListener {
            synchronized(frameSyncLock) {
                frameAvailable = true
                frameSyncLock.notifyAll()
            }
        }

        try {
            extractor.setDataSource(context, clipUri, null)
            var videoTrack = -1
            var format: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val f = extractor.getTrackFormat(i)
                val mime = f.getString(MediaFormat.KEY_MIME) ?: continue
                if (mime.startsWith("video/")) {
                    videoTrack = i
                    format = f
                    break
                }
            }
            require(videoTrack >= 0 && format != null) { "No video track in source." }
            extractor.selectTrack(videoTrack)
            extractor.seekTo(trimStartMs * 1000L, MediaExtractor.SEEK_TO_CLOSEST_SYNC)

            decoder = MediaCodec.createDecoderByType(format.getString(MediaFormat.KEY_MIME)!!)
            decoder.configure(format, decoderSurface, null, 0)
            decoder.start()

            val bufferInfo = MediaCodec.BufferInfo()
            var inputDone = false
            var outputDone = false
            val endTrimUs = (trimStartMs + totalDurationMs) * 1000L

            while (!outputDone && coroutineContext.isActive) {
                if (!inputDone) {
                    val inIdx = decoder.dequeueInputBuffer(10_000L)
                    if (inIdx >= 0) {
                        val buf = decoder.getInputBuffer(inIdx)!!
                        val size = extractor.readSampleData(buf, 0)
                        if (size < 0 || extractor.sampleTime > endTrimUs) {
                            decoder.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            inputDone = true
                        } else {
                            decoder.queueInputBuffer(inIdx, 0, size, extractor.sampleTime, 0)
                            extractor.advance()
                        }
                    }
                }

                val outIdx = decoder.dequeueOutputBuffer(bufferInfo, 10_000L)
                if (outIdx >= 0) {
                    val doRender = bufferInfo.size != 0 && bufferInfo.presentationTimeUs >= trimStartMs * 1000L
                    decoder.releaseOutputBuffer(outIdx, doRender)
                    if (doRender) {
                        synchronized(frameSyncLock) {
                            while (!frameAvailable) {
                                frameSyncLock.wait(500L)
                                if (!frameAvailable) break
                            }
                            frameAvailable = false
                        }
                        surfaceTexture.updateTexImage()
                        surfaceTexture.getTransformMatrix(texMatrix)

                        val relPtsUs = (bufferInfo.presentationTimeUs - trimStartMs * 1000L).coerceAtLeast(0L)
                        val relMs = relPtsUs / 1000L
                        val state = EffectEvaluator.evaluate(relMs, project.beatMarkers, project.effectParameters)

                        effectRenderer.drawOesFrame(
                            texMatrix = texMatrix,
                            state = state,
                            srcWidth = srcWidth,
                            srcHeight = srcHeight,
                            dstWidth = outWidth,
                            dstHeight = outHeight,
                            rotationDegrees = rotationDegrees
                        )
                        eglCore.setPresentationTime(encoderSurface, relPtsUs * 1000L)
                        eglCore.swapBuffers(encoderSurface)
                        onFrameEncoded(relMs)
                    }
                    if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                        outputDone = true
                    }
                }
            }
        } finally {
            runCatching { decoder?.stop() }
            runCatching { decoder?.release() }
            runCatching { decoderSurface.release() }
            runCatching { surfaceTexture.release() }
            runCatching { extractor.release() }
        }
    }

    private fun drainVideoEncoder(
        encoder: MediaCodec,
        bufferInfo: MediaCodec.BufferInfo,
        muxer: MediaMuxer,
        currentTrackIndex: Int,
        endOfStream: Boolean,
        allowStartMuxer: Boolean,
        onMuxerStarted: () -> Unit
    ): Int {
        var trackIndex = currentTrackIndex
        while (true) {
            val outIdx = encoder.dequeueOutputBuffer(bufferInfo, if (endOfStream) 10_000L else 0L)
            if (outIdx == MediaCodec.INFO_TRY_AGAIN_LATER) {
                if (!endOfStream) break
            } else if (outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                if (trackIndex < 0) {
                    trackIndex = muxer?.addTrack(encoder.outputFormat)
                    if (allowStartMuxer) {
                        muxer?.start()
                        onMuxerStarted()
                    }
                }
            } else if (outIdx >= 0) {
                val encodedData = encoder.getOutputBuffer(outIdx)
                if (encodedData != null && bufferInfo.size > 0 &&
                    (bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0 &&
                    trackIndex >= 0 && allowStartMuxer
                ) {
                    encodedData.position(bufferInfo.offset)
                    encodedData.limit(bufferInfo.offset + bufferInfo.size)
                    muxer?.writeSampleData(trackIndex, encodedData, bufferInfo)
                }
                encoder.releaseOutputBuffer(outIdx, false)
                if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) break
            }
        }
        return trackIndex
    }

    private fun hasAudioStream(uri: Uri): Boolean {
        val extractor = MediaExtractor()
        return try {
            extractor.setDataSource(context, uri, null)
            (0 until extractor.trackCount).any {
                extractor.getTrackFormat(it).getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true
            }
        } catch (_: Throwable) {
            false
        } finally {
            runCatching { extractor.release() }
        }
    }

    private fun encodeAndMuxAudio(
        audioUri: Uri,
        trimStartMs: Long,
        maxDurationMs: Long,
        volume: Float,
        muxer: MediaMuxer,
        waitForVideoTrackReady: () -> Boolean,
        onMuxerStart: () -> Unit
    ): Int {
        val extractor = MediaExtractor()
        var decoder: MediaCodec? = null
        var encoder: MediaCodec? = null
        var audioTrackIndex = -1
        var muxerStarted = false

        try {
            extractor.setDataSource(context, audioUri, null)
            var srcTrack = -1
            var srcFormat: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val f = extractor.getTrackFormat(i)
                val mime = f.getString(MediaFormat.KEY_MIME) ?: continue
                if (mime.startsWith("audio/")) {
                    srcTrack = i
                    srcFormat = f
                    break
                }
            }
            if (srcTrack < 0 || srcFormat == null) return -1

            extractor.selectTrack(srcTrack)
            extractor.seekTo(trimStartMs * 1000L, MediaExtractor.SEEK_TO_CLOSEST_SYNC)

            val sampleRate = srcFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            val channelCount = if (srcFormat.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                srcFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceIn(1, 2)
            } else 2

            decoder = MediaCodec.createDecoderByType(srcFormat.getString(MediaFormat.KEY_MIME)!!)
            decoder.configure(srcFormat, null, null, 0)
            decoder.start()

            val encFormat = MediaFormat.createAudioFormat(
                MediaFormat.MIMETYPE_AUDIO_AAC,
                sampleRate,
                channelCount
            ).apply {
                setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
                setInteger(MediaFormat.KEY_BIT_RATE, 128_000)
                setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 16_384)
            }
            encoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC)
            encoder.configure(encFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            encoder.start()

            val decInfo = MediaCodec.BufferInfo()
            val encInfo = MediaCodec.BufferInfo()
            var decInDone = false
            var decOutDone = false
            var encOutDone = false
            val endUs = (trimStartMs + maxDurationMs) * 1000L

            while (!encOutDone) {
                if (!decInDone) {
                    val inIdx = decoder.dequeueInputBuffer(5_000L)
                    if (inIdx >= 0) {
                        val buf = decoder.getInputBuffer(inIdx)!!
                        val size = extractor.readSampleData(buf, 0)
                        if (size < 0 || extractor.sampleTime > endUs) {
                            decoder.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            decInDone = true
                        } else {
                            decoder.queueInputBuffer(inIdx, 0, size, extractor.sampleTime, 0)
                            extractor.advance()
                        }
                    }
                }

                if (!decOutDone) {
                    val outIdx = decoder.dequeueOutputBuffer(decInfo, 5_000L)
                    if (outIdx >= 0) {
                        val pcmBuf = decoder.getOutputBuffer(outIdx)
                        val encInIdx = encoder.dequeueInputBuffer(10_000L)
                        if (encInIdx >= 0) {
                            val encBuf = encoder.getInputBuffer(encInIdx)!!
                            encBuf.clear()
                            if (pcmBuf != null && decInfo.size > 0) {
                                pcmBuf.position(decInfo.offset)
                                pcmBuf.limit(decInfo.offset + decInfo.size)
                                copyPcmWithVolume(pcmBuf, encBuf, volume)
                                val relPtsUs = (decInfo.presentationTimeUs - trimStartMs * 1000L).coerceAtLeast(0L)
                                encoder.queueInputBuffer(encInIdx, 0, decInfo.size.coerceAtMost(encBuf.capacity()), relPtsUs, 0)
                            } else if ((decInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                                encoder.queueInputBuffer(encInIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                decOutDone = true
                            }
                        }
                        decoder.releaseOutputBuffer(outIdx, false)
                        if ((decInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                            decOutDone = true
                        }
                    }
                }

                val encOutIdx = encoder.dequeueOutputBuffer(encInfo, 5_000L)
                if (encOutIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    if (audioTrackIndex < 0) {
                        audioTrackIndex = muxer?.addTrack(encoder.outputFormat)
                        if (waitForVideoTrackReady() && !muxerStarted) {
                            muxer?.start()
                            muxerStarted = true
                            onMuxerStart()
                        }
                    }
                } else if (encOutIdx >= 0) {
                    val outBuf = encoder.getOutputBuffer(encOutIdx)
                    if (outBuf != null && encInfo.size > 0 &&
                        (encInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0 &&
                        muxerStarted && audioTrackIndex >= 0
                    ) {
                        outBuf.position(encInfo.offset)
                        outBuf.limit(encInfo.offset + encInfo.size)
                        muxer?.writeSampleData(audioTrackIndex, outBuf, encInfo)
                    }
                    encoder.releaseOutputBuffer(encOutIdx, false)
                    if ((encInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                        encOutDone = true
                    }
                }
            }
            return audioTrackIndex
        } finally {
            runCatching { decoder?.stop() }
            runCatching { decoder?.release() }
            runCatching { encoder?.stop() }
            runCatching { encoder?.release() }
            runCatching { extractor.release() }
        }
    }

    private fun copyPcmWithVolume(src: ByteBuffer, dst: ByteBuffer, volume: Float) {
        if (kotlin.math.abs(volume - 1.0f) < 0.01f && src.remaining() <= dst.remaining()) {
            dst.put(src)
            return
        }
        val shortSrc = src.order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
        val shortDst = dst.order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
        val count = minOf(shortSrc.remaining(), shortDst.remaining())
        for (i in 0 until count) {
            val scaled = (shortSrc.get(i) * volume).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
            shortDst.put(scaled.toShort())
        }
        dst.position(count * 2)
    }

    private fun saveMp4ToMoviesVexel(sourceFile: File, fileName: String): Uri {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Video.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/Vexel")
                put(MediaStore.Video.Media.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
                ?: throw IllegalStateException("Failed to create MediaStore entry in Movies/Vexel.")
            resolver.openOutputStream(uri)?.use { out ->
                FileInputStream(sourceFile).use { input ->
                    input.copyTo(out)
                }
            }
            values.clear()
            values.put(MediaStore.Video.Media.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            uri
        } else {
            @Suppress("DEPRECATION")
            val moviesDir = File(
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES),
                "Vexel"
            ).apply { mkdirs() }
            val destFile = File(moviesDir, fileName)
            sourceFile.copyTo(destFile, overwrite = true)
            MediaScannerConnection.scanFile(context, arrayOf(destFile.absolutePath), arrayOf("video/mp4"), null)
            Uri.fromFile(destFile)
        }
    }
}
