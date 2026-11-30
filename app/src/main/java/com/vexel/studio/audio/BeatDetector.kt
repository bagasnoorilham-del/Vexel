package com.vexel.studio.audio

import com.vexel.studio.domain.model.BeatMarker
import java.util.UUID
import kotlin.math.sqrt

/**
 * Pure signal-processing beat detector using:
 * 1. RMS Energy over short windows (~40ms)
 * 2. Moving-average smoothing
 * 3. Adaptive threshold (local mean + sensitivity * local stdDev)
 * 4. Peak detection with minimum beat interval enforcement
 */
object BeatDetector {

    fun detectBeats(
        pcmSamples: ShortArray,
        sampleRateHz: Int,
        windowMs: Int = 40,
        minBeatIntervalMs: Long = 260L,
        sensitivity: Float = 1.35f
    ): List<BeatMarker> {
        if (pcmSamples.isEmpty() || sampleRateHz <= 0) return emptyList()

        val samplesPerWindow = ((sampleRateHz * windowMs) / 1000).coerceAtLeast(64)
        val windowCount = pcmSamples.size / samplesPerWindow
        if (windowCount < 4) return emptyList()

        // 1. RMS Energy per window
        val rms = FloatArray(windowCount)
        for (w in 0 until windowCount) {
            val start = w * samplesPerWindow
            val end = start + samplesPerWindow
            var sumSq = 0.0
            for (i in start until end) {
                val normalized = pcmSamples[i] / 32768.0
                sumSq += normalized * normalized
            }
            rms[w] = sqrt(sumSq / samplesPerWindow).toFloat()
        }

        // 2. Smooth RMS with 3-tap kernel [0.25, 0.5, 0.25]
        val smoothed = FloatArray(windowCount)
        for (w in 0 until windowCount) {
            val prev = if (w > 0) rms[w - 1] else rms[w]
            val next = if (w < windowCount - 1) rms[w + 1] else rms[w]
            smoothed[w] = 0.25f * prev + 0.5f * rms[w] + 0.25f * next
        }

        // 3. Adaptive threshold using sliding local context (approx 1.2s)
        val contextRadius = (600 / windowMs).coerceAtLeast(4)
        val beats = mutableListOf<BeatMarker>()
        var lastBeatMs = -minBeatIntervalMs

        for (w in 1 until windowCount - 1) {
            val current = smoothed[w]
            // Must be a local peak
            if (current <= smoothed[w - 1] || current < smoothed[w + 1]) continue

            val ctxStart = (w - contextRadius).coerceAtLeast(0)
            val ctxEnd = (w + contextRadius).coerceAtMost(windowCount - 1)
            val count = (ctxEnd - ctxStart + 1).toFloat()

            var mean = 0f
            for (k in ctxStart..ctxEnd) mean += smoothed[k]
            mean /= count

            var variance = 0f
            for (k in ctxStart..ctxEnd) {
                val diff = smoothed[k] - mean
                variance += diff * diff
            }
            val stdDev = sqrt(variance / count)
            val threshold = mean + sensitivity * stdDev

            if (current > threshold && current > 0.03f) {
                val timestampMs = (w.toLong() * samplesPerWindow * 1000L) / sampleRateHz
                if (timestampMs - lastBeatMs >= minBeatIntervalMs) {
                    beats.add(
                        BeatMarker(
                            id = UUID.randomUUID().toString(),
                            timestampMs = timestampMs,
                            isAutoDetected = true
                        )
                    )
                    lastBeatMs = timestampMs
                }
            }
        }

        return beats
    }
}
