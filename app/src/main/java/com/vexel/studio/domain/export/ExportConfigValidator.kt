package com.vexel.studio.domain.export

import com.vexel.studio.domain.model.ExportSettings
import com.vexel.studio.domain.model.VexelProject

sealed class ExportValidationResult {
    data object Valid : ExportValidationResult()
    data class Invalid(val reason: String) : ExportValidationResult()
}

object ExportConfigValidator {

    fun validate(project: VexelProject, settings: ExportSettings = project.exportSettings): ExportValidationResult {
        val clip = project.clip ?: return ExportValidationResult.Invalid("No video or image clip selected.")
        if (clip.uriString.isBlank()) {
            return ExportValidationResult.Invalid("Media source URI is missing.")
        }
        if (clip.effectiveDurationMs < 100L) {
            return ExportValidationResult.Invalid("Clip duration must be at least 0.1 seconds.")
        }
        if (settings.resolution.width <= 0 || settings.resolution.height <= 0) {
            return ExportValidationResult.Invalid("Invalid export resolution.")
        }
        if (settings.fps.value !in listOf(30, 60)) {
            return ExportValidationResult.Invalid("Unsupported export frame rate.")
        }
        if (settings.targetBitrateBps <= 0) {
            return ExportValidationResult.Invalid("Invalid target bitrate.")
        }
        return ExportValidationResult.Valid
    }

    fun ensureEvenDimension(value: Int): Int {
        return if (value % 2 == 0) value else value - 1
    }
}
