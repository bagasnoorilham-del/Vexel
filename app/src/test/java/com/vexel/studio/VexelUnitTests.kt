package com.vexel.studio

import com.vexel.studio.audio.BeatDetector
import com.vexel.studio.audio.WaveformCalculator
import com.vexel.studio.domain.effects.EffectEvaluator
import com.vexel.studio.domain.effects.EffectPresets
import com.vexel.studio.domain.export.ExportConfigValidator
import com.vexel.studio.domain.export.ExportValidationResult
import com.vexel.studio.domain.model.BeatMarker
import com.vexel.studio.domain.model.EasingType
import com.vexel.studio.domain.model.EffectPresetId
import com.vexel.studio.domain.model.ExportSettings
import com.vexel.studio.domain.model.MediaClip
import com.vexel.studio.domain.model.MediaType
import com.vexel.studio.domain.model.VexelProject
import com.vexel.studio.domain.timeline.TimelineCalculator
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VexelUnitTests {

    @Test
    fun beatMarkerCalculation_enforcesSpacingAndSorts() {
        val initial = listOf(
            BeatMarker("b1", 1000L),
            BeatMarker("b2", 2000L)
        )
        // Too close to 1000L (within 100ms) -> should be rejected
        val rejected = TimelineCalculator.addBeatMarkerSorted(initial, BeatMarker("b3", 1050L))
        assertEquals(2, rejected.size)

        // Valid intermediate marker -> should be inserted and sorted
        val added = TimelineCalculator.addBeatMarkerSorted(initial, BeatMarker("b4", 1500L))
        assertEquals(3, added.size)
        assertEquals(listOf(1000L, 1500L, 2000L), added.map { it.timestampMs })
    }

    @Test
    fun waveformCalculation_normalizesAndCapsBuckets() {
        val samples = ShortArray(1000) { i ->
            if (i in 200..250) 20000 else 1000
        }
        val peaks = WaveformCalculator.computeWaveformPeaks(samples, bucketCount = 50)
        assertEquals(50, peaks.size)
        assertTrue(peaks.all { it in 0.04f..1.0f })
        assertTrue(peaks.max() == 1.0f)
    }

    @Test
    fun beatDetection_detectsPeriodicEnergySpikes() {
        val sampleRate = 16000
        val totalSamples = sampleRate * 3 // 3 seconds
        val pcm = ShortArray(totalSamples) { 200 }
        // Inject strong beat impulses at 0.5s, 1.5s, 2.5s
        val beatTimesSec = listOf(0.5, 1.5, 2.5)
        for (sec in beatTimesSec) {
            val center = (sec * sampleRate).toInt()
            for (offset in -320..320) {
                val idx = center + offset
                if (idx in pcm.indices) {
                    pcm[idx] = 28000
                }
            }
        }
        val detected = BeatDetector.detectBeats(pcm, sampleRateHz = sampleRate)
        assertTrue("Expected at least 2 detected beats, got ${detected.size}", detected.size >= 2)
    }

    @Test
    fun effectEvaluation_isDeterministicAndRespondsToBeats() {
        val params = EffectPresets.getDefaultParameters(EffectPresetId.HARD_VELOCITY)
        val beats = listOf(BeatMarker("1", 1000L))

        val atBeat1 = EffectEvaluator.evaluate(1000L, beats, params)
        val atBeat2 = EffectEvaluator.evaluate(1000L, beats, params)
        assertEquals(atBeat1, atBeat2)

        val afterRecovery = EffectEvaluator.evaluate(1500L, beats, params)
        assertTrue("Zoom should be stronger at beat than after recovery", atBeat1.zoomScale > afterRecovery.zoomScale)

        // Verify easing bounds
        for (easing in EasingType.entries) {
            assertEquals(0f, EffectEvaluator.applyEasing(0f, easing), 0.02f)
            assertEquals(1f, EffectEvaluator.applyEasing(1f, easing), 0.02f)
        }
    }

    @Test
    fun timelinePosition_formatsAndConvertsCorrectly() {
        assertEquals("01:05.3", TimelineCalculator.formatDurationMs(65_340L))
        assertEquals(0.5f, TimelineCalculator.positionToProgress(5000L, 10_000L), 0.001f)
        assertEquals(2500L, TimelineCalculator.progressToPosition(0.25f, 10_000L))
    }

    @Test
    fun projectSerialization_roundTripsCleanly() {
        val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
        val project = VexelProject(
            id = "proj-1",
            name = "Test Edit",
            createdAtMs = 1000L,
            updatedAtMs = 2000L,
            clip = MediaClip("content://video/1", MediaType.VIDEO, "clip.mp4", 8000L),
            beatMarkers = listOf(BeatMarker("m1", 500L)),
            activePresetId = EffectPresetId.ULTIMATE_COMBO,
            effectParameters = EffectPresets.getDefaultParameters(EffectPresetId.ULTIMATE_COMBO),
            exportSettings = ExportSettings()
        )
        val encoded = json.encodeToString(project)
        val decoded = json.decodeFromString<VexelProject>(encoded)
        assertEquals(project, decoded)
    }

    @Test
    fun exportConfigValidator_rejectsMissingClipAndAcceptsValid() {
        val emptyProject = VexelProject("id1", "Empty", 0L, 0L)
        assertTrue(ExportConfigValidator.validate(emptyProject) is ExportValidationResult.Invalid)

        val validProject = emptyProject.copy(
            clip = MediaClip("content://video/1", MediaType.VIDEO, "clip.mp4", 5000L)
        )
        assertTrue(ExportConfigValidator.validate(validProject) is ExportValidationResult.Valid)
        assertFalse(ExportConfigValidator.ensureEvenDimension(1081) % 2 != 0)
    }
}
