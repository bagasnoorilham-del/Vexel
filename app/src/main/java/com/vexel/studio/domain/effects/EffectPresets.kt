package com.vexel.studio.domain.effects

import com.vexel.studio.domain.model.EasingType
import com.vexel.studio.domain.model.EdgeWrapMode
import com.vexel.studio.domain.model.EffectParameters
import com.vexel.studio.domain.model.EffectPresetId
import com.vexel.studio.domain.model.WaveDirection

data class EffectPreset(
    val id: EffectPresetId,
    val defaultParameters: EffectParameters
)

object EffectPresets {

    val all: List<EffectPreset> = listOf(
        EffectPreset(
            id = EffectPresetId.SOFT_VELOCITY,
            defaultParameters = EffectParameters(
                intensity = 0.65f,
                speed = 0.9f,
                beatSync = true,
                easingType = EasingType.EASE_OUT,
                edgeWrapMode = EdgeWrapMode.MIRROR,
                shakeIntensity = 0.018f,
                shakeSpeed = 0.9f,
                shakeXWeight = 0.8f,
                shakeYWeight = 1.0f,
                zoomStrength = 0.10f,
                zoomRecoveryMs = 340L,
                blurAmount = 0.15f,
                blurSamples = 6
            )
        ),
        EffectPreset(
            id = EffectPresetId.HARD_VELOCITY,
            defaultParameters = EffectParameters(
                intensity = 0.85f,
                speed = 1.25f,
                beatSync = true,
                easingType = EasingType.CUBIC_BEZIER,
                edgeWrapMode = EdgeWrapMode.MIRROR,
                shakeIntensity = 0.045f,
                shakeSpeed = 1.4f,
                shakeXWeight = 1.0f,
                shakeYWeight = 1.0f,
                zoomStrength = 0.24f,
                zoomRecoveryMs = 220L,
                blurAmount = 0.35f,
                blurSamples = 6,
                rgbSplitDistance = 0.008f,
                rgbSplitIntensity = 0.55f
            )
        ),
        EffectPreset(
            id = EffectPresetId.BASS_IMPACT,
            defaultParameters = EffectParameters(
                intensity = 0.8f,
                speed = 1.0f,
                beatSync = true,
                easingType = EasingType.CUBIC_BEZIER,
                edgeWrapMode = EdgeWrapMode.MIRROR,
                zoomStrength = 0.28f,
                zoomRecoveryMs = 260L,
                flashIntensity = 0.30f,
                flashDurationMs = 160L,
                blurAmount = 0.20f,
                blurSamples = 6
            )
        ),
        EffectPreset(
            id = EffectPresetId.WAVE_DISTORTION,
            defaultParameters = EffectParameters(
                intensity = 0.75f,
                speed = 1.1f,
                beatSync = true,
                easingType = EasingType.CUBIC_BEZIER,
                waveAmplitude = 0.032f,
                waveFrequency = 7.5f,
                waveDirection = WaveDirection.COMBINED,
                edgeWrapMode = EdgeWrapMode.MIRROR
            )
        ),
        EffectPreset(
            id = EffectPresetId.VERTICAL_WAVE,
            defaultParameters = EffectParameters(
                intensity = 0.7f,
                speed = 1.0f,
                beatSync = true,
                easingType = EasingType.EASE_IN_OUT,
                waveAmplitude = 0.028f,
                waveFrequency = 8.0f,
                waveDirection = WaveDirection.VERTICAL,
                edgeWrapMode = EdgeWrapMode.MIRROR
            )
        ),
        EffectPreset(
            id = EffectPresetId.HORIZONTAL_WAVE,
            defaultParameters = EffectParameters(
                intensity = 0.7f,
                speed = 1.0f,
                beatSync = true,
                easingType = EasingType.EASE_IN_OUT,
                waveAmplitude = 0.028f,
                waveFrequency = 8.0f,
                waveDirection = WaveDirection.HORIZONTAL,
                edgeWrapMode = EdgeWrapMode.MIRROR
            )
        ),
        EffectPreset(
            id = EffectPresetId.MIRROR_SHAKE,
            defaultParameters = EffectParameters(
                intensity = 0.8f,
                speed = 1.15f,
                beatSync = true,
                easingType = EasingType.CUBIC_BEZIER,
                edgeWrapMode = EdgeWrapMode.MIRROR,
                tileScale = 1.05f,
                shakeIntensity = 0.05f,
                shakeSpeed = 1.3f,
                shakeXWeight = 1.0f,
                shakeYWeight = 0.85f,
                blurAmount = 0.25f,
                blurSamples = 6
            )
        ),
        EffectPreset(
            id = EffectPresetId.CINEMATIC_BLUR,
            defaultParameters = EffectParameters(
                intensity = 0.75f,
                speed = 1.0f,
                beatSync = true,
                easingType = EasingType.EASE_OUT,
                edgeWrapMode = EdgeWrapMode.MIRROR,
                blurAmount = 0.65f,
                blurDirectionDeg = 15f,
                blurSamples = 8,
                zoomStrength = 0.08f,
                zoomRecoveryMs = 300L
            )
        ),
        EffectPreset(
            id = EffectPresetId.RGB_SPLIT,
            defaultParameters = EffectParameters(
                intensity = 0.8f,
                speed = 1.0f,
                beatSync = true,
                easingType = EasingType.EASE_OUT,
                edgeWrapMode = EdgeWrapMode.MIRROR,
                rgbSplitDistance = 0.016f,
                rgbSplitDirectionDeg = 12f,
                rgbSplitIntensity = 0.9f
            )
        ),
        EffectPreset(
            id = EffectPresetId.FLASH_BEAT,
            defaultParameters = EffectParameters(
                intensity = 0.75f,
                speed = 1.0f,
                beatSync = true,
                easingType = EasingType.EASE_OUT,
                edgeWrapMode = EdgeWrapMode.MIRROR,
                flashIntensity = 0.45f,
                flashDurationMs = 180L
            )
        ),
        EffectPreset(
            id = EffectPresetId.SMOOTH_ZOOM,
            defaultParameters = EffectParameters(
                intensity = 0.75f,
                speed = 0.95f,
                beatSync = true,
                easingType = EasingType.CUBIC_BEZIER,
                edgeWrapMode = EdgeWrapMode.MIRROR,
                zoomStrength = 0.22f,
                zoomRecoveryMs = 380L
            )
        ),
        EffectPreset(
            id = EffectPresetId.ULTIMATE_COMBO,
            defaultParameters = EffectParameters(
                intensity = 0.82f,
                speed = 1.2f,
                beatSync = true,
                easingType = EasingType.CUBIC_BEZIER,
                waveAmplitude = 0.014f,
                waveFrequency = 6.0f,
                waveDirection = WaveDirection.COMBINED,
                edgeWrapMode = EdgeWrapMode.MIRROR,
                shakeIntensity = 0.036f,
                shakeSpeed = 1.25f,
                zoomStrength = 0.22f,
                zoomRecoveryMs = 240L,
                blurAmount = 0.28f,
                blurSamples = 6,
                rgbSplitDistance = 0.010f,
                rgbSplitIntensity = 0.65f,
                flashIntensity = 0.25f,
                flashDurationMs = 150L
            )
        )
    )

    fun getDefaultParameters(id: EffectPresetId): EffectParameters {
        return all.firstOrNull { it.id == id }?.defaultParameters ?: EffectParameters()
    }
}
