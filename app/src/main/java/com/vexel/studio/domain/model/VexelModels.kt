package com.vexel.studio.domain.model

import kotlinx.serialization.Serializable

@Serializable
enum class MediaType {
    VIDEO,
    IMAGE
}

@Serializable
data class MediaClip(
    val uriString: String,
    val mediaType: MediaType,
    val displayName: String,
    val durationMs: Long,
    val trimStartMs: Long = 0L,
    val trimEndMs: Long = durationMs,
    val width: Int = 1080,
    val height: Int = 1920,
    val fps: Float = 30f,
    val rotationDegrees: Int = 0
) {
    val effectiveDurationMs: Long
        get() = (trimEndMs - trimStartMs).coerceAtLeast(100L)
}

@Serializable
data class AudioTrackConfig(
    val uriString: String,
    val displayName: String,
    val durationMs: Long,
    val trimStartMs: Long = 0L,
    val trimEndMs: Long = durationMs,
    val volume: Float = 1.0f,
    val waveformPeaks: List<Float> = emptyList()
) {
    val effectiveDurationMs: Long
        get() = (trimEndMs - trimStartMs).coerceAtLeast(100L)
}

@Serializable
data class BeatMarker(
    val id: String,
    val timestampMs: Long,
    val isAutoDetected: Boolean = false
)

@Serializable
enum class EasingType(val label: String) {
    LINEAR("Linear"),
    EASE_IN("Ease In"),
    EASE_OUT("Ease Out"),
    EASE_IN_OUT("Ease In Out"),
    CUBIC_BEZIER("Cubic Bezier")
}

@Serializable
enum class WaveDirection(val label: String) {
    HORIZONTAL("Horizontal"),
    VERTICAL("Vertical"),
    COMBINED("Combined")
}

@Serializable
enum class EdgeWrapMode(val label: String, val shaderCode: Int) {
    MIRROR("Mirror Edge", 0),
    REPEAT("Repeat Tile", 1),
    CLAMP("Clamp", 2)
}

@Serializable
enum class EffectPresetId(val displayName: String, val description: String) {
    NONE("Original", "No visual effects applied"),
    SOFT_VELOCITY("Soft Velocity", "Gentle beat-synced camera drift & zoom"),
    HARD_VELOCITY("Hard Velocity", "Punchy jedag-jedug beat shake & snap zoom"),
    BASS_IMPACT("Bass Impact", "Deep beat zoom pulse with subtle flash"),
    WAVE_DISTORTION("Wave Distortion", "Dynamic fluid wave warp synced to beats"),
    VERTICAL_WAVE("Vertical Wave", "Vertical rhythmic wave displacement"),
    HORIZONTAL_WAVE("Horizontal Wave", "Horizontal rhythmic wave displacement"),
    MIRROR_SHAKE("Mirror Shake", "Motion-tile mirrored edge velocity shake"),
    CINEMATIC_BLUR("Cinematic Blur", "Directional motion blur on beat peaks"),
    RGB_SPLIT("RGB Split", "Controlled chromatic aberration channel split"),
    FLASH_BEAT("Flash Beat", "Crisp exposure flash pulse on every beat"),
    SMOOTH_ZOOM("Smooth Zoom", "Smooth cubic-bezier impact zoom recovery"),
    ULTIMATE_COMBO("Ultimate Combo", "Balanced jedag-jedug: shake, zoom, RGB & flash")
}

@Serializable
data class EffectParameters(
    // Global controls
    val intensity: Float = 0.7f, // 0f..1f
    val speed: Float = 1.0f, // 0.25f..2.5f
    val beatSync: Boolean = true,
    val easingType: EasingType = EasingType.CUBIC_BEZIER,
    val startTimeMs: Long = 0L,
    val durationMs: Long = 0L, // 0L means entire clip duration

    // Wave Warp Pro
    val waveAmplitude: Float = 0.0f, // 0f..0.15f
    val waveFrequency: Float = 6.0f, // 1f..20f
    val wavePhase: Float = 0.0f,
    val waveDirection: WaveDirection = WaveDirection.COMBINED,

    // Edge Mirror / Motion Tile
    val edgeWrapMode: EdgeWrapMode = EdgeWrapMode.MIRROR,
    val tileScale: Float = 1.0f, // 0.5f..2.0f
    val tileOffsetX: Float = 0.0f,
    val tileOffsetY: Float = 0.0f,

    // Velocity Shake
    val shakeIntensity: Float = 0.0f, // 0f..0.12f
    val shakeSpeed: Float = 1.0f, // 0.5f..3.0f
    val shakeXWeight: Float = 1.0f,
    val shakeYWeight: Float = 1.0f,
    val shakeBeatSensitivity: Float = 0.8f,

    // Impact Zoom
    val zoomStrength: Float = 0.0f, // 0f..0.5f
    val zoomSpeed: Float = 1.0f,
    val zoomCenterX: Float = 0.5f,
    val zoomCenterY: Float = 0.5f,
    val zoomRecoveryMs: Long = 280L,
    val zoomBeatSensitivity: Float = 0.9f,

    // Directional Motion Blur
    val blurAmount: Float = 0.0f, // 0f..1.0f
    val blurDirectionDeg: Float = 0.0f,
    val blurSamples: Int = 6,

    // Chromatic Aberration
    val rgbSplitDistance: Float = 0.0f, // 0f..0.03f
    val rgbSplitDirectionDeg: Float = 0.0f,
    val rgbSplitIntensity: Float = 0.0f,

    // Exposure Flash
    val flashIntensity: Float = 0.0f, // 0f..1.0f
    val flashDurationMs: Long = 180L,
    val flashBeatSensitivity: Float = 0.85f
)

@Serializable
enum class ExportResolution(val label: String, val width: Int, val height: Int, val defaultBitrate: Int) {
    HD_720P("720p HD", 720, 1280, 6_000_000),
    FHD_1080P("1080p Full HD", 1080, 1920, 12_000_000)
}

@Serializable
enum class ExportFps(val label: String, val value: Int) {
    FPS_30("30 FPS", 30),
    FPS_60("60 FPS", 60)
}

@Serializable
enum class ExportQuality(val label: String, val multiplier: Float) {
    STANDARD("Standard", 0.75f),
    HIGH("High", 1.0f),
    ULTRA("Ultra", 1.4f)
}

@Serializable
data class ExportSettings(
    val resolution: ExportResolution = ExportResolution.FHD_1080P,
    val fps: ExportFps = ExportFps.FPS_30,
    val quality: ExportQuality = ExportQuality.HIGH
) {
    val targetBitrateBps: Int
        get() = (resolution.defaultBitrate * quality.multiplier * if (fps == ExportFps.FPS_60) 1.35f else 1.0f).toInt()
}

@Serializable
data class VexelProject(
    val id: String,
    val name: String,
    val createdAtMs: Long,
    val updatedAtMs: Long,
    val clip: MediaClip? = null,
    val audioTrack: AudioTrackConfig? = null,
    val beatMarkers: List<BeatMarker> = emptyList(),
    val activePresetId: EffectPresetId = EffectPresetId.NONE,
    val effectParameters: EffectParameters = EffectParameters(),
    val exportSettings: ExportSettings = ExportSettings()
)
