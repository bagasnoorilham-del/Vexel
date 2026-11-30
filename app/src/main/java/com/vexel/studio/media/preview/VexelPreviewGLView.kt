package com.vexel.studio.media.preview

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.SurfaceTexture
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaPlayer
import android.net.Uri
import android.opengl.GLSurfaceView
import android.os.Handler
import android.os.Looper
import android.view.Surface
import com.vexel.studio.domain.effects.EffectEvaluator
import com.vexel.studio.domain.model.AudioTrackConfig
import com.vexel.studio.domain.model.BeatMarker
import com.vexel.studio.domain.model.EffectParameters
import com.vexel.studio.domain.model.MediaClip
import com.vexel.studio.domain.model.MediaType
import com.vexel.studio.renderer.VexelEffectRenderer
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10

class VexelPreviewGLView(context: Context) : GLSurfaceView(context) {

    private val renderer = PreviewRenderer()
    private val mainHandler = Handler(Looper.getMainLooper())

    private var currentClip: MediaClip? = null
    private var currentAudio: AudioTrackConfig? = null
    private var beatMarkers: List<BeatMarker> = emptyList()
    private var effectParameters: EffectParameters = EffectParameters()

    private val isPlaying = AtomicBoolean(false)
    private val currentPositionMs = AtomicLong(0L)
    private val pendingSeekMs = AtomicLong(-1L)

    private var onPositionChanged: ((Long) -> Unit)? = null
    private var onPlaybackStateChanged: ((Boolean) -> Unit)? = null
    private var onError: ((String) -> Unit)? = null

    private var decoderThread: Thread? = null
    private val stopDecoder = AtomicBoolean(false)
    private var mediaPlayer: MediaPlayer? = null

    init {
        setEGLContextClientVersion(2)
        setRenderer(renderer)
        renderMode = RENDERMODE_CONTINUOUSLY
    }

    fun setCallbacks(
        onPositionChanged: (Long) -> Unit,
        onPlaybackStateChanged: (Boolean) -> Unit,
        onError: (String) -> Unit
    ) {
        this.onPositionChanged = onPositionChanged
        this.onPlaybackStateChanged = onPlaybackStateChanged
        this.onError = onError
    }

    fun updateEffects(beats: List<BeatMarker>, params: EffectParameters) {
        this.beatMarkers = beats
        this.effectParameters = params
    }

    fun setMedia(clip: MediaClip?, audio: AudioTrackConfig?) {
        val clipChanged = currentClip?.uriString != clip?.uriString ||
            currentClip?.mediaType != clip?.mediaType ||
            currentClip?.trimStartMs != clip?.trimStartMs ||
            currentClip?.trimEndMs != clip?.trimEndMs

        val audioChanged = currentAudio?.uriString != audio?.uriString ||
            currentAudio?.trimStartMs != audio?.trimStartMs ||
            currentAudio?.trimEndMs != audio?.trimEndMs

        currentClip = clip
        currentAudio = audio

        mediaPlayer?.setVolume(audio?.volume ?: 1f, audio?.volume ?: 1f)

        if (clipChanged) {
            pause()
            currentPositionMs.set(0L)
            stopVideoDecoder()
            if (clip != null) {
                if (clip.mediaType == MediaType.IMAGE) {
                    loadImageForPreview(clip)
                } else {
                    startVideoDecoder(clip)
                }
            }
        }

        if (audioChanged || clipChanged) {
            setupAudioPlayer(clip, audio)
        }
    }

    fun play() {
        val clip = currentClip ?: return
        if (currentPositionMs.get() >= clip.effectiveDurationMs - 40L) {
            seekTo(0L)
        }
        isPlaying.set(true)
        onPlaybackStateChanged?.invoke(true)
        runCatching {
            val mp = mediaPlayer
            if (mp != null) {
                val audioOffset = (currentAudio?.trimStartMs ?: clip.trimStartMs) + currentPositionMs.get()
                mp.seekTo(audioOffset.toInt())
                mp.start()
            }
        }
    }

    fun pause() {
        isPlaying.set(false)
        onPlaybackStateChanged?.invoke(false)
        runCatching {
            if (mediaPlayer?.isPlaying == true) {
                mediaPlayer?.pause()
            }
        }
    }

    fun seekTo(positionMs: Long) {
        val clip = currentClip ?: return
        val clamped = positionMs.coerceIn(0L, clip.effectiveDurationMs)
        currentPositionMs.set(clamped)
        pendingSeekMs.set(clamped)
        onPositionChanged?.invoke(clamped)
        runCatching {
            val mp = mediaPlayer
            if (mp != null) {
                val audioOffset = (currentAudio?.trimStartMs ?: clip.trimStartMs) + clamped
                mp.seekTo(audioOffset.toInt())
            }
        }
    }

    fun releaseResources() {
        pause()
        stopVideoDecoder()
        releaseAudioPlayer()
        queueEvent { renderer.release() }
    }

    override fun onDetachedFromWindow() {
        releaseResources()
        super.onDetachedFromWindow()
    }

    private fun loadImageForPreview(clip: MediaClip) {
        Thread {
            runCatching {
                val uri = Uri.parse(clip.uriString)
                val opts = BitmapFactory.Options().apply {
                    inSampleSize = calculateInSampleSize(clip.width, clip.height, 1440, 1440)
                }
                val bmp = context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, opts)
                } ?: throw IllegalStateException("Cannot decode image.")
                queueEvent {
                    renderer.setPendingImageBitmap(bmp)
                }
            }.onFailure { err ->
                mainHandler.post {
                    onError?.invoke(err.message ?: "Failed to load image preview.")
                }
            }
        }.start()
    }

    private fun setupAudioPlayer(clip: MediaClip?, audio: AudioTrackConfig?) {
        releaseAudioPlayer()
        val audioUriString = audio?.uriString ?: if (clip?.mediaType == MediaType.VIDEO) clip.uriString else null
        if (audioUriString == null) return

        runCatching {
            val mp = MediaPlayer()
            mp.setDataSource(context, Uri.parse(audioUriString))
            val vol = audio?.volume ?: 1.0f
            mp.setVolume(vol, vol)
            mp.prepare()
            mediaPlayer = mp
        }
    }

    private fun releaseAudioPlayer() {
        runCatching { mediaPlayer?.stop() }
        runCatching { mediaPlayer?.release() }
        mediaPlayer = null
    }

    private fun startVideoDecoder(clip: MediaClip) {
        stopVideoDecoder()
        stopDecoder.set(false)
        decoderThread = Thread {
            val extractor = MediaExtractor()
            var codec: MediaCodec? = null
            try {
                // Wait briefly for SurfaceTexture to be initialized on GL thread
                var surface = renderer.awaitVideoSurface(2500L)
                if (surface == null) {
                    throw IllegalStateException("OpenGL surface not ready for video preview.")
                }

                extractor.setDataSource(context, Uri.parse(clip.uriString), null)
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
                require(videoTrack >= 0 && format != null) {
                    "No compatible video track found."
                }
                extractor.selectTrack(videoTrack)
                val mime = format.getString(MediaFormat.KEY_MIME)!!
                codec = MediaCodec.createDecoderByType(mime)
                codec.configure(format, surface, null, 0)
                codec.start()

                val bufferInfo = MediaCodec.BufferInfo()
                var lastDecodedPosMs = -1L
                var lastTickWallNs = System.nanoTime()

                // Seek to initial trimStart
                extractor.seekTo(clip.trimStartMs * 1000L, MediaExtractor.SEEK_TO_CLOSEST_SYNC)

                while (!stopDecoder.get()) {
                    val nowNs = System.nanoTime()
                    val deltaMs = ((nowNs - lastTickWallNs) / 1_000_000L).coerceIn(0L, 100L)
                    lastTickWallNs = nowNs

                    val seekTarget = pendingSeekMs.getAndSet(-1L)
                    if (seekTarget >= 0L) {
                        codec.flush()
                        val targetUs = (clip.trimStartMs + seekTarget) * 1000L
                        extractor.seekTo(targetUs, MediaExtractor.SEEK_TO_CLOSEST_SYNC)
                        lastDecodedPosMs = -1L
                    }

                    val playing = isPlaying.get()
                    if (playing) {
                        val nextPos = currentPositionMs.addAndGet(deltaMs)
                        if (nextPos >= clip.effectiveDurationMs) {
                            currentPositionMs.set(0L)
                            mainHandler.post {
                                seekTo(0L)
                                pause()
                            }
                            continue
                        }
                        mainHandler.post { onPositionChanged?.invoke(nextPos) }
                    }

                    val targetClipMs = clip.trimStartMs + currentPositionMs.get()

                    // Decode until we reach targetClipMs (or render one frame after seek)
                    if (playing || lastDecodedPosMs < 0L || kotlin.math.abs(lastDecodedPosMs - targetClipMs) > 45L) {
                        val inIdx = codec.dequeueInputBuffer(5_000L)
                        if (inIdx >= 0) {
                            val inBuf = codec.getInputBuffer(inIdx)!!
                            val sampleSize = extractor.readSampleData(inBuf, 0)
                            if (sampleSize < 0) {
                                codec.queueInputBuffer(
                                    inIdx, 0, 0, 0L,
                                    MediaCodec.BUFFER_FLAG_END_OF_STREAM
                                )
                            } else {
                                codec.queueInputBuffer(inIdx, 0, sampleSize, extractor.sampleTime, 0)
                                extractor.advance()
                            }
                        }

                        val outIdx = codec.dequeueOutputBuffer(bufferInfo, 5_000L)
                        if (outIdx >= 0) {
                            val ptsMs = bufferInfo.presentationTimeUs / 1000L
                            val render = ptsMs >= targetClipMs - 40L || !playing
                            codec.releaseOutputBuffer(outIdx, render)
                            if (render) {
                                lastDecodedPosMs = ptsMs
                                renderer.markVideoFrameAvailable()
                            }
                            if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                                codec.flush()
                                extractor.seekTo(clip.trimStartMs * 1000L, MediaExtractor.SEEK_TO_CLOSEST_SYNC)
                            }
                        }
                    } else {
                        Thread.sleep(12L)
                    }
                }
            } catch (t: Throwable) {
                if (!stopDecoder.get()) {
                    mainHandler.post {
                        onError?.invoke(t.message ?: "Video preview decoding error.")
                    }
                }
            } finally {
                runCatching { codec?.stop() }
                runCatching { codec?.release() }
                runCatching { extractor.release() }
            }
        }.apply {
            name = "VexelPreviewDecoder"
            start()
        }
    }

    private fun stopVideoDecoder() {
        stopDecoder.set(true)
        decoderThread?.interrupt()
        decoderThread = null
    }

    private fun calculateInSampleSize(srcW: Int, srcH: Int, reqW: Int, reqH: Int): Int {
        var inSampleSize = 1
        if (srcH > reqH || srcW > reqW) {
            val halfH = srcH / 2
            val halfW = srcW / 2
            while (halfH / inSampleSize >= reqH && halfW / inSampleSize >= reqW) {
                inSampleSize *= 2
            }
        }
        return inSampleSize
    }

    private inner class PreviewRenderer : Renderer {

        private val effectRenderer = VexelEffectRenderer()
        private var surfaceTexture: SurfaceTexture? = null
        private var videoSurface: Surface? = null
        private val surfaceReadyLock = Object()

        private val texMatrix = FloatArray(16)
        private val frameAvailable = AtomicBoolean(false)

        private var viewWidth = 1080
        private var viewHeight = 1920
        private var pendingImageBitmap: Bitmap? = null
        private var imageLastTickNs = System.nanoTime()

        override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
            val oesTexId = effectRenderer.init()
            synchronized(surfaceReadyLock) {
                surfaceTexture?.release()
                videoSurface?.release()
                val st = SurfaceTexture(oesTexId)
                st.setOnFrameAvailableListener {
                    frameAvailable.set(true)
                }
                surfaceTexture = st
                videoSurface = Surface(st)
                surfaceReadyLock.notifyAll()
            }
        }

        override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
            viewWidth = width.coerceAtLeast(1)
            viewHeight = height.coerceAtLeast(1)
        }

        override fun onDrawFrame(gl: GL10?) {
            val clip = currentClip ?: return

            pendingImageBitmap?.let { bmp ->
                effectRenderer.uploadImageBitmap(bmp)
                bmp.recycle()
                pendingImageBitmap = null
            }

            // Advance clock for Image clips on GL thread
            if (clip.mediaType == MediaType.IMAGE) {
                val nowNs = System.nanoTime()
                val deltaMs = ((nowNs - imageLastTickNs) / 1_000_000L).coerceIn(0L, 100L)
                imageLastTickNs = nowNs
                if (isPlaying.get()) {
                    val nextPos = currentPositionMs.addAndGet(deltaMs)
                    if (nextPos >= clip.effectiveDurationMs) {
                        currentPositionMs.set(0L)
                        mainHandler.post {
                            seekTo(0L)
                            pause()
                        }
                    } else {
                        mainHandler.post { onPositionChanged?.invoke(nextPos) }
                    }
                }
            } else {
                if (frameAvailable.compareAndSet(true, false)) {
                    runCatching {
                        surfaceTexture?.updateTexImage()
                        surfaceTexture?.getTransformMatrix(texMatrix)
                    }
                }
            }

            val state = EffectEvaluator.evaluate(
                timestampMs = currentPositionMs.get(),
                beatMarkers = beatMarkers,
                params = effectParameters
            )

            if (clip.mediaType == MediaType.IMAGE) {
                effectRenderer.drawImageFrame(
                    state = state,
                    srcWidth = clip.width,
                    srcHeight = clip.height,
                    dstWidth = viewWidth,
                    dstHeight = viewHeight
                )
            } else {
                effectRenderer.drawOesFrame(
                    texMatrix = texMatrix,
                    state = state,
                    srcWidth = clip.width,
                    srcHeight = clip.height,
                    dstWidth = viewWidth,
                    dstHeight = viewHeight,
                    rotationDegrees = clip.rotationDegrees
                )
            }
        }

        fun setPendingImageBitmap(bitmap: Bitmap) {
            pendingImageBitmap?.recycle()
            pendingImageBitmap = bitmap
        }

        fun markVideoFrameAvailable() {
            frameAvailable.set(true)
        }

        fun awaitVideoSurface(timeoutMs: Long): Surface? {
            synchronized(surfaceReadyLock) {
                if (videoSurface == null) {
                    surfaceReadyLock.wait(timeoutMs)
                }
                return videoSurface
            }
        }

        fun release() {
            synchronized(surfaceReadyLock) {
                videoSurface?.release()
                videoSurface = null
                surfaceTexture?.release()
                surfaceTexture = null
            }
            pendingImageBitmap?.recycle()
            pendingImageBitmap = null
            effectRenderer.release()
        }
    }
}
