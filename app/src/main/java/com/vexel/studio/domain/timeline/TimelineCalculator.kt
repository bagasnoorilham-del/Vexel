package com.vexel.studio.domain.timeline

import com.vexel.studio.domain.model.BeatMarker
import java.util.Locale
import kotlin.math.abs

object TimelineCalculator {

    fun formatDurationMs(ms: Long): String {
        val safeMs = ms.coerceAtLeast(0L)
        val totalSeconds = safeMs / 1000L
        val minutes = totalSeconds / 60L
        val seconds = totalSeconds % 60L
        val tenths = (safeMs % 1000L) / 100L
        return String.format(Locale.US, "%02d:%02d.%d", minutes, seconds, tenths)
    }

    fun positionToProgress(positionMs: Long, totalDurationMs: Long): Float {
        if (totalDurationMs <= 0L) return 0f
        return (positionMs.toFloat() / totalDurationMs.toFloat()).coerceIn(0f, 1f)
    }

    fun progressToPosition(progress: Float, totalDurationMs: Long): Long {
        if (totalDurationMs <= 0L) return 0L
        return (progress.coerceIn(0f, 1f) * totalDurationMs).toLong()
    }

    fun canAddBeatMarker(
        existingMarkers: List<BeatMarker>,
        candidateMs: Long,
        minSpacingMs: Long = 100L
    ): Boolean {
        if (candidateMs < 0L) return false
        return existingMarkers.none { abs(it.timestampMs - candidateMs) < minSpacingMs }
    }

    fun addBeatMarkerSorted(
        existingMarkers: List<BeatMarker>,
        newMarker: BeatMarker,
        minSpacingMs: Long = 100L
    ): List<BeatMarker> {
        if (!canAddBeatMarker(existingMarkers, newMarker.timestampMs, minSpacingMs)) {
            return existingMarkers
        }
        return (existingMarkers + newMarker).sortedBy { it.timestampMs }
    }
}
