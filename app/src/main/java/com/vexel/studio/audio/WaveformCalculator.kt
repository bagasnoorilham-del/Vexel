package com.vexel.studio.audio

import kotlin.math.abs
import kotlin.math.max

object WaveformCalculator {

    /**
     * Downsamples raw 16-bit PCM samples into [bucketCount] normalized peak amplitudes in [0f, 1f].
     */
    fun computeWaveformPeaks(samples: ShortArray, bucketCount: Int = 140): List<Float> {
        if (samples.isEmpty() || bucketCount <= 0) return emptyList()
        val total = samples.size
        val step = max(1, total / bucketCount)
        val rawPeaks = FloatArray(bucketCount)
        var globalMax = 1f

        for (b in 0 until bucketCount) {
            val start = b * step
            if (start >= total) break
            val end = ((b + 1) * step).coerceAtMost(total)
            var peak = 0f
            for (i in start until end) {
                val amp = abs(samples[i].toInt()).toFloat()
                if (amp > peak) peak = amp
            }
            rawPeaks[b] = peak
            if (peak > globalMax) globalMax = peak
        }

        return rawPeaks.map { (it / globalMax).coerceIn(0.04f, 1f) }
    }
}
