package com.vexel.studio.domain.effects

import com.vexel.studio.domain.model.BeatMarker
import com.vexel.studio.domain.model.EasingType
import com.vexel.studio.domain.model.EdgeWrapMode
import com.vexel.studio.domain.model.EffectParameters
import com.vexel.studio.domain.model.WaveDirection
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin

/**
 * Deterministic frame-by-frame effect state sent to the OpenGL ES 2.0 shader uniforms.
 * Both Preview and Export evaluate this exact same function so output matches preview.
 */
data class EvaluatedEffectState(
    val waveAmpX: Float = 0f,
    val waveAmpY: Float = 0f,
    val waveFrequency: Float = 6f,
    val wavePhase: Float = 0f,
    val shakeOffsetX: Float = 0f,
    val shakeOffsetY: Float = 0f,
    val zoomScale: Float = 1f,
    val zoomCenterX: Float = 0.5f,
    val zoomCenterY: Float = 0.5f,
    val blurAmount: Float = 0f,
    val blurDirX: Float = 1f,
    val blurDirY: Float = 0f,
    val blurSamples: Int = 6,
    val rgbSplitOffsetX: Float = 0f,
    val rgbSplitOffsetY: Float = 0f,
    val exposureBoost: Float = 0f,
    val edgeWrapMode: Int = EdgeWrapMode.MIRROR.shaderCode,
    val tileScale: Float = 1f,
    val tileOffsetX: Float = 0f,
    val tileOffsetY: Float = 0f
)

object EffectEvaluator {

    fun evaluate(
        timestampMs: Long,
        beatMarkers: List<BeatMarker>,
        params: EffectParameters
    ): EvaluatedEffectState {
        // Check effect active time window if configured
        if (params.durationMs > 0L) {
            val endMs = params.startTimeMs + params.durationMs
            if (timestampMs < params.startTimeMs || timestampMs > endMs) {
                return EvaluatedEffectState(
                    edgeWrapMode = params.edgeWrapMode.shaderCode,
                    tileScale = params.tileScale,
                    tileOffsetX = params.tileOffsetX,
                    tileOffsetY = params.tileOffsetY
                )
            }
        }

        val intensity = params.intensity.coerceIn(0f, 1f)
        if (intensity <= 0.001f) {
            return EvaluatedEffectState(
                edgeWrapMode = params.edgeWrapMode.shaderCode,
                tileScale = params.tileScale,
                tileOffsetX = params.tileOffsetX,
                tileOffsetY = params.tileOffsetY
            )
        }

        val timeSec = (timestampMs / 1000.0) * params.speed.coerceIn(0.25f, 2.5f)
        val beatPulseZoom = computeBeatEnvelope(
            timestampMs = timestampMs,
            beatMarkers = beatMarkers,
            beatSync = params.beatSync,
            recoveryMs = params.zoomRecoveryMs,
            easingType = params.easingType
        )
        val beatPulseFlash = computeBeatEnvelope(
            timestampMs = timestampMs,
            beatMarkers = beatMarkers,
            beatSync = params.beatSync,
            recoveryMs = params.flashDurationMs,
            easingType = EasingType.EASE_OUT
        )

        // 1. Wave Warp Pro
        val waveBeatBoost = if (params.beatSync) 0.45f + 0.55f * beatPulseZoom else 1.0f
        val effectiveWaveAmp = params.waveAmplitude * intensity * waveBeatBoost
        val waveAmpX = when (params.waveDirection) {
            WaveDirection.HORIZONTAL, WaveDirection.COMBINED -> effectiveWaveAmp
            WaveDirection.VERTICAL -> 0f
        }
        val waveAmpY = when (params.waveDirection) {
            WaveDirection.VERTICAL -> effectiveWaveAmp
            WaveDirection.COMBINED -> effectiveWaveAmp * 0.7f
            WaveDirection.HORIZONTAL -> 0f
        }
        val wavePhase = (params.wavePhase + (timeSec * 4.5)).toFloat()

        // 2. Velocity Shake (strictly deterministic harmonic motion, zero randomness)
        val shakeDrive = if (params.beatSync) {
            val sensitivity = params.shakeBeatSensitivity.coerceIn(0f, 1f)
            (1f - sensitivity) * 0.35f + sensitivity * beatPulseZoom
        } else {
            1.0f
        }
        val sSpeed = params.shakeSpeed.coerceIn(0.5f, 3.0f)
        val shakeT = timeSec * sSpeed * 18.0
        val rawShakeX = (sin(shakeT * 1.13) * 0.65 + cos(shakeT * 2.41) * 0.35).toFloat()
        val rawShakeY = (cos(shakeT * 1.37) * 0.65 + sin(shakeT * 2.11) * 0.35).toFloat()
        val shakeOffsetX = rawShakeX * params.shakeIntensity * intensity * shakeDrive * params.shakeXWeight
        val shakeOffsetY = rawShakeY * params.shakeIntensity * intensity * shakeDrive * params.shakeYWeight

        // 3. Impact Zoom
        val zoomDrive = if (params.beatSync) {
            val sens = params.zoomBeatSensitivity.coerceIn(0f, 1f)
            (1f - sens) * 0.25f + sens * beatPulseZoom
        } else {
            (0.5 + 0.5 * sin(timeSec * params.zoomSpeed * 3.0)).toFloat()
        }
        val zoomScale = 1.0f + (params.zoomStrength * intensity * zoomDrive).coerceIn(0f, 0.75f)

        // 4. Directional Motion Blur
        val blurDrive = if (params.beatSync) 0.25f + 0.75f * beatPulseZoom else 1.0f
        val blurAmount = (params.blurAmount * intensity * blurDrive).coerceIn(0f, 1f)
        val blurRad = (params.blurDirectionDeg * PI / 180.0)
        val blurDirX = cos(blurRad).toFloat()
        val blurDirY = sin(blurRad).toFloat()

        // 5. Chromatic Aberration (RGB Split)
        val rgbDrive = if (params.beatSync) 0.2f + 0.8f * beatPulseZoom else 1.0f
        val rgbMag = params.rgbSplitDistance * params.rgbSplitIntensity * intensity * rgbDrive
        val rgbRad = (params.rgbSplitDirectionDeg * PI / 180.0)
        val rgbOffsetX = (cos(rgbRad) * rgbMag).toFloat()
        val rgbOffsetY = (sin(rgbRad) * rgbMag).toFloat()

        // 6. Exposure Flash
        val flashDrive = if (params.beatSync) {
            beatPulseFlash * params.flashBeatSensitivity.coerceIn(0f, 1f)
        } else {
            0.35f * (0.5f + 0.5f * sin((timeSec * 4.0)).toFloat())
        }
        val exposureBoost = (params.flashIntensity * intensity * flashDrive).coerceIn(0f, 0.85f)

        return EvaluatedEffectState(
            waveAmpX = waveAmpX,
            waveAmpY = waveAmpY,
            waveFrequency = params.waveFrequency,
            wavePhase = wavePhase,
            shakeOffsetX = shakeOffsetX,
            shakeOffsetY = shakeOffsetY,
            zoomScale = zoomScale,
            zoomCenterX = params.zoomCenterX,
            zoomCenterY = params.zoomCenterY,
            blurAmount = blurAmount,
            blurDirX = blurDirX,
            blurDirY = blurDirY,
            blurSamples = params.blurSamples.coerceIn(2, 10),
            rgbSplitOffsetX = rgbOffsetX,
            rgbSplitOffsetY = rgbOffsetY,
            exposureBoost = exposureBoost,
            edgeWrapMode = params.edgeWrapMode.shaderCode,
            tileScale = params.tileScale.coerceIn(0.5f, 2.0f),
            tileOffsetX = params.tileOffsetX,
            tileOffsetY = params.tileOffsetY
        )
    }

    /**
     * Returns 1.0 right at a beat timestamp, smoothly decaying to 0.0 over recoveryMs.
     * If no beat markers are present, falls back to a steady 120 BPM (500ms) pulse when beatSync is active.
     */
    fun computeBeatEnvelope(
        timestampMs: Long,
        beatMarkers: List<BeatMarker>,
        beatSync: Boolean,
        recoveryMs: Long,
        easingType: EasingType
    ): Float {
        if (!beatSync) return 1.0f
        val safeRecovery = recoveryMs.coerceAtLeast(60L)

        val elapsedSinceBeat = if (beatMarkers.isNotEmpty()) {
            var latestBeat = Long.MIN_VALUE
            for (marker in beatMarkers) {
                if (marker.timestampMs <= timestampMs && marker.timestampMs > latestBeat) {
                    latestBeat = marker.timestampMs
                }
            }
            if (latestBeat == Long.MIN_VALUE) return 0f
            timestampMs - latestBeat
        } else {
            // Fallback 120 BPM pulse (every 500 ms) so presets still preview dynamically before beats are marked
            timestampMs.coerceAtLeast(0L) % 500L
        }

        if (elapsedSinceBeat >= safeRecovery) return 0f
        val normalized = (elapsedSinceBeat.toFloat() / safeRecovery.toFloat()).coerceIn(0f, 1f)
        // We want 1.0 at t=0 and 0.0 at t=1
        val easedProgress = applyEasing(normalized, easingType)
        return (1.0f - easedProgress).coerceIn(0f, 1f)
    }

    fun applyEasing(t: Float, easingType: EasingType): Float {
        val x = t.coerceIn(0f, 1f)
        return when (easingType) {
            EasingType.LINEAR -> x
            EasingType.EASE_IN -> x * x * x
            EasingType.EASE_OUT -> 1f - (1f - x).pow(3)
            EasingType.EASE_IN_OUT -> {
                if (x < 0.5f) 4f * x * x * x else 1f - (-2f * x + 2f).pow(3) / 2f
            }
            EasingType.CUBIC_BEZIER -> {
                // Fast snap-out cubic bezier (0.16, 1.0, 0.3, 1.0) approximation
                cubicBezierY(x, 0.16f, 1.0f, 0.3f, 1.0f)
            }
        }
    }

    private fun cubicBezierY(t: Float, p1x: Float, p1y: Float, p2x: Float, p2y: Float): Float {
        // Solve u for x(u) = t using 5 Newton-Raphson iterations
        var u = t
        for (i in 0 until 5) {
            val inv = 1f - u
            val x = 3f * inv * inv * u * p1x + 3f * inv * u * u * p2x + u * u * u
            val dx = 3f * inv * inv * p1x + 6f * inv * u * (p2x - p1x) + 3f * u * u * (1f - p2x)
            if (kotlin.math.abs(dx) < 1e-5f) break
            u = (u - (x - t) / dx).coerceIn(0f, 1f)
        }
        val inv = 1f - u
        return (3f * inv * inv * u * p1y + 3f * inv * u * u * p2y + u * u * u).coerceIn(0f, 1f)
    }
}
