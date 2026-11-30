package com.vexel.studio.audio

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import com.vexel.studio.domain.model.BeatMarker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.nio.ByteOrder

data class AudioAnalysisResult(
    val waveformPeaks: List<Float>,
    val detectedBeats: List<BeatMarker>,
    val sampleRateHz: Int
)

class AudioAnalyzer(private val context: Context) {

    suspend fun analyzeAudio(
        uriString: String,
        trimStartMs: Long = 0L,
        trimEndMs: Long = Long.MAX_VALUE,
        bucketCount: Int = 140
    ): Result<AudioAnalysisResult> = withContext(Dispatchers.IO) {
        runCatching {
            val uri = Uri.parse(uriString)
            val extractor = MediaExtractor()
            var codec: MediaCodec? = null

            try {
                extractor.setDataSource(context, uri, null)
                var audioTrackIndex = -1
                var audioFormat: MediaFormat? = null
                for (i in 0 until extractor.trackCount) {
                    val format = extractor.getTrackFormat(i)
                    val mime = format.getString(MediaFormat.KEY_MIME) ?: continue
                    if (mime.startsWith("audio/")) {
                        audioTrackIndex = i
                        audioFormat = format
                        break
                    }
                }

                require(audioTrackIndex >= 0 && audioFormat != null) {
                    "No compatible audio track found in selected file."
                }

                extractor.selectTrack(audioTrackIndex)
                if (trimStartMs > 0L) {
                    extractor.seekTo(trimStartMs * 1000L, MediaExtractor.SEEK_TO_CLOSEST_SYNC)
                }

                val mime = audioFormat.getString(MediaFormat.KEY_MIME)!!
                val sampleRate = audioFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                val channelCount = if (audioFormat.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                    audioFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                } else 1

                codec = MediaCodec.createDecoderByType(mime)
                codec.configure(audioFormat, null, null, 0)
                codec.start()

                val monoSamples = ArrayList<Short>(sampleRate * 10)
                val bufferInfo = MediaCodec.BufferInfo()
                var sawInputEOS = false
                var sawOutputEOS = false
                val timeoutUs = 10_000L
                // Cap analysis to 90 seconds of audio to protect mid-range device RAM
                val maxAnalyzedSamples = sampleRate * 90

                while (!sawOutputEOS && monoSamples.size < maxAnalyzedSamples) {
                    if (!sawInputEOS) {
                        val inIdx = codec.dequeueInputBuffer(timeoutUs)
                        if (inIdx >= 0) {
                            val inputBuffer = codec.getInputBuffer(inIdx)!!
                            val sampleSize = extractor.readSampleData(inputBuffer, 0)
                            if (sampleSize < 0) {
                                codec.queueInputBuffer(
                                    inIdx, 0, 0, 0L,
                                    MediaCodec.BUFFER_FLAG_END_OF_STREAM
                                )
                                sawInputEOS = true
                            } else {
                                val ptsUs = extractor.sampleTime
                                if (trimEndMs < Long.MAX_VALUE && ptsUs > trimEndMs * 1000L) {
                                    codec.queueInputBuffer(
                                        inIdx, 0, 0, 0L,
                                        MediaCodec.BUFFER_FLAG_END_OF_STREAM
                                    )
                                    sawInputEOS = true
                                } else {
                                    codec.queueInputBuffer(inIdx, 0, sampleSize, ptsUs, 0)
                                    extractor.advance()
                                }
                            }
                        }
                    }

                    val outIdx = codec.dequeueOutputBuffer(bufferInfo, timeoutUs)
                    if (outIdx >= 0) {
                        val outBuf = codec.getOutputBuffer(outIdx)
                        if (outBuf != null && bufferInfo.size > 0) {
                            outBuf.position(bufferInfo.offset)
                            outBuf.limit(bufferInfo.offset + bufferInfo.size)
                            val shortBuf = outBuf.order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
                            val chunk = ShortArray(shortBuf.remaining())
                            shortBuf.get(chunk)

                            var i = 0
                            while (i < chunk.size && monoSamples.size < maxAnalyzedSamples) {
                                if (channelCount <= 1) {
                                    monoSamples.add(chunk[i])
                                } else {
                                    var sum = 0
                                    val chCount = minOf(channelCount, chunk.size - i)
                                    for (c in 0 until chCount) {
                                        sum += chunk[i + c].toInt()
                                    }
                                    monoSamples.add((sum / chCount).toShort())
                                }
                                i += channelCount.coerceAtLeast(1)
                            }
                        }
                        codec.releaseOutputBuffer(outIdx, false)
                        if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                            sawOutputEOS = true
                        }
                    }
                }

                val pcmArray = monoSamples.toShortArray()
                val peaks = WaveformCalculator.computeWaveformPeaks(pcmArray, bucketCount)
                val beats = BeatDetector.detectBeats(
                    pcmSamples = pcmArray,
                    sampleRateHz = sampleRate
                ).map { marker ->
                    marker.copy(timestampMs = marker.timestampMs + trimStartMs)
                }

                AudioAnalysisResult(
                    waveformPeaks = peaks,
                    detectedBeats = beats,
                    sampleRateHz = sampleRate
                )
            } finally {
                runCatching { codec?.stop() }
                runCatching { codec?.release() }
                runCatching { extractor.release() }
            }
        }
    }
}
