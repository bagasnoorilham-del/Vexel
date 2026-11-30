package com.vexel.studio.ui.editor

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.vexel.studio.audio.AudioAnalyzer
import com.vexel.studio.data.repository.ProjectRepository
import com.vexel.studio.domain.effects.EffectPresets
import com.vexel.studio.domain.model.BeatMarker
import com.vexel.studio.domain.model.EffectParameters
import com.vexel.studio.domain.model.EffectPresetId
import com.vexel.studio.domain.model.ExportFps
import com.vexel.studio.domain.model.ExportQuality
import com.vexel.studio.domain.model.ExportResolution
import com.vexel.studio.domain.model.MediaType
import com.vexel.studio.domain.model.VexelProject
import com.vexel.studio.domain.timeline.TimelineCalculator
import com.vexel.studio.media.MediaMetadataHelper
import com.vexel.studio.media.exporter.ExportProgress
import com.vexel.studio.media.exporter.ExportResult
import com.vexel.studio.media.exporter.VexelVideoExporter
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

sealed class ExportUiState {
    data object Idle : ExportUiState()
    data class Exporting(val progress: ExportProgress) : ExportUiState()
    data class Completed(val outputUri: Uri, val fileName: String) : ExportUiState()
    data class Failed(val message: String) : ExportUiState()
}

data class EditorUiState(
    val project: VexelProject? = null,
    val isLoading: Boolean = true,
    val currentPositionMs: Long = 0L,
    val isPlaying: Boolean = false,
    val isAnalyzingAudio: Boolean = false,
    val selectedPresetPreview: EffectPresetId = EffectPresetId.NONE,
    val errorMessage: String? = null,
    val infoMessage: String? = null,
    val exportState: ExportUiState = ExportUiState.Idle
)

class EditorViewModel(
    private val projectId: String,
    private val projectRepository: ProjectRepository,
    private val metadataHelper: MediaMetadataHelper,
    private val audioAnalyzer: AudioAnalyzer,
    private val videoExporter: VexelVideoExporter
) : ViewModel() {

    private val _uiState = MutableStateFlow(EditorUiState())
    val uiState: StateFlow<EditorUiState> = _uiState.asStateFlow()

    private val beatUndoStack = ArrayDeque<List<BeatMarker>>()
    private var exportJob: Job? = null

    init {
        loadProject()
    }

    private fun loadProject() {
        viewModelScope.launch {
            val loaded = projectRepository.getProjectById(projectId)
            if (loaded == null) {
                _uiState.update {
                    it.copy(isLoading = false, errorMessage = "Project could not be loaded.")
                }
                return@launch
            }

            var missingMediaWarning: String? = null
            if (loaded.clip != null && !projectRepository.isUriAccessible(loaded.clip.uriString)) {
                missingMediaWarning = "Source media file was moved or deleted. Please re-import media."
            } else if (loaded.audioTrack != null && !projectRepository.isUriAccessible(loaded.audioTrack.uriString)) {
                missingMediaWarning = "Audio file was moved or deleted. Please re-import audio."
            }

            _uiState.update {
                it.copy(
                    project = loaded,
                    isLoading = false,
                    selectedPresetPreview = loaded.activePresetId,
                    errorMessage = missingMediaWarning
                )
            }
        }
    }

    fun importVideo(uri: Uri) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            metadataHelper.extractVideoClip(uri)
                .onSuccess { clip ->
                    updateAndSaveProject { it.copy(clip = clip) }
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            currentPositionMs = 0L,
                            infoMessage = "Imported ${clip.displayName}"
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = err.message ?: "Failed to import video."
                        )
                    }
                }
        }
    }

    fun importImage(uri: Uri) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            metadataHelper.extractImageClip(uri)
                .onSuccess { clip ->
                    updateAndSaveProject { it.copy(clip = clip) }
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            currentPositionMs = 0L,
                            infoMessage = "Imported photo ${clip.displayName}"
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = err.message ?: "Failed to import image."
                        )
                    }
                }
        }
    }

    fun importAudio(uri: Uri) {
        viewModelScope.launch {
            _uiState.update { it.copy(isAnalyzingAudio = true, errorMessage = null) }
            metadataHelper.extractAudioConfig(uri)
                .onSuccess { audioConfig ->
                    val analysis = audioAnalyzer.analyzeAudio(
                        uriString = audioConfig.uriString,
                        trimStartMs = audioConfig.trimStartMs,
                        trimEndMs = audioConfig.trimEndMs
                    )
                    val peaks = analysis.getOrNull()?.waveformPeaks ?: emptyList()
                    val autoBeats = analysis.getOrNull()?.detectedBeats ?: emptyList()

                    val updatedAudio = audioConfig.copy(waveformPeaks = peaks)
                    pushBeatUndo()
                    updateAndSaveProject { proj ->
                        proj.copy(
                            audioTrack = updatedAudio,
                            beatMarkers = autoBeats
                        )
                    }
                    _uiState.update {
                        it.copy(
                            isAnalyzingAudio = false,
                            infoMessage = if (autoBeats.isNotEmpty()) {
                                "Loaded ${audioConfig.displayName} • ${autoBeats.size} beats detected"
                            } else {
                                "Loaded ${audioConfig.displayName}. Use MARK BEAT to add beats manually."
                            }
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isAnalyzingAudio = false,
                            errorMessage = err.message ?: "Failed to import audio."
                        )
                    }
                }
        }
    }

    fun updateImageDuration(durationMs: Long) {
        val clip = _uiState.value.project?.clip ?: return
        if (clip.mediaType != MediaType.IMAGE) return
        val clamped = durationMs.coerceIn(1000L, 60_000L)
        updateAndSaveProject {
            it.copy(clip = clip.copy(durationMs = clamped, trimStartMs = 0L, trimEndMs = clamped))
        }
    }

    fun updateClipTrim(trimStartMs: Long, trimEndMs: Long) {
        val clip = _uiState.value.project?.clip ?: return
        val safeStart = trimStartMs.coerceIn(0L, (clip.durationMs - 200L).coerceAtLeast(0L))
        val safeEnd = trimEndMs.coerceIn(safeStart + 200L, clip.durationMs)
        updateAndSaveProject {
            it.copy(clip = clip.copy(trimStartMs = safeStart, trimEndMs = safeEnd))
        }
    }

    fun updateAudioVolume(volume: Float) {
        val audio = _uiState.value.project?.audioTrack ?: return
        updateAndSaveProject {
            it.copy(audioTrack = audio.copy(volume = volume.coerceIn(0f, 1f)))
        }
    }

    fun updateAudioTrim(trimStartMs: Long) {
        val audio = _uiState.value.project?.audioTrack ?: return
        val safeStart = trimStartMs.coerceIn(0L, (audio.durationMs - 500L).coerceAtLeast(0L))
        updateAndSaveProject {
            it.copy(audioTrack = audio.copy(trimStartMs = safeStart))
        }
    }

    fun markBeatAtCurrentPosition() {
        val proj = _uiState.value.project ?: return
        val pos = _uiState.value.currentPositionMs
        val marker = BeatMarker(
            id = UUID.randomUUID().toString(),
            timestampMs = pos,
            isAutoDetected = false
        )
        val nextMarkers = TimelineCalculator.addBeatMarkerSorted(proj.beatMarkers, marker)
        if (nextMarkers.size != proj.beatMarkers.size) {
            pushBeatUndo()
            updateAndSaveProject { it.copy(beatMarkers = nextMarkers) }
        }
    }

    fun undoBeatMarkers() {
        if (beatUndoStack.isEmpty()) return
        val previous = beatUndoStack.removeLast()
        updateAndSaveProject { it.copy(beatMarkers = previous) }
    }

    fun deleteBeatMarker(id: String) {
        val proj = _uiState.value.project ?: return
        pushBeatUndo()
        updateAndSaveProject { it.copy(beatMarkers = proj.beatMarkers.filterNot { m -> m.id == id }) }
    }

    fun clearAllBeats() {
        val proj = _uiState.value.project ?: return
        if (proj.beatMarkers.isEmpty()) return
        pushBeatUndo()
        updateAndSaveProject { it.copy(beatMarkers = emptyList()) }
    }

    fun selectPresetForPreview(presetId: EffectPresetId) {
        _uiState.update { it.copy(selectedPresetPreview = presetId) }
    }

    fun applySelectedPreset() {
        val presetId = _uiState.value.selectedPresetPreview
        val defaults = EffectPresets.getDefaultParameters(presetId)
        updateAndSaveProject {
            it.copy(
                activePresetId = presetId,
                effectParameters = defaults
            )
        }
        _uiState.update { it.copy(infoMessage = "Applied ${presetId.displayName}") }
    }

    fun updateEffectIntensity(intensity: Float) {
        val proj = _uiState.value.project ?: return
        updateAndSaveProject {
            it.copy(effectParameters = proj.effectParameters.copy(intensity = intensity.coerceIn(0f, 1f)))
        }
    }

    fun updateEffectSpeed(speed: Float) {
        val proj = _uiState.value.project ?: return
        updateAndSaveProject {
            it.copy(effectParameters = proj.effectParameters.copy(speed = speed.coerceIn(0.25f, 2.5f)))
        }
    }

    fun toggleBeatSync(enabled: Boolean) {
        val proj = _uiState.value.project ?: return
        updateAndSaveProject {
            it.copy(effectParameters = proj.effectParameters.copy(beatSync = enabled))
        }
    }

    fun resetEffectParameters() {
        val proj = _uiState.value.project ?: return
        val defaults = EffectPresets.getDefaultParameters(proj.activePresetId)
        updateAndSaveProject {
            it.copy(effectParameters = defaults)
        }
    }

    fun updateExportSettings(
        resolution: ExportResolution? = null,
        fps: ExportFps? = null,
        quality: ExportQuality? = null
    ) {
        val proj = _uiState.value.project ?: return
        val current = proj.exportSettings
        updateAndSaveProject {
            it.copy(
                exportSettings = current.copy(
                    resolution = resolution ?: current.resolution,
                    fps = fps ?: current.fps,
                    quality = quality ?: current.quality
                )
            )
        }
    }

    fun startExport() {
        val proj = _uiState.value.project ?: return
        exportJob?.cancel()
        exportJob = viewModelScope.launch {
            _uiState.update { it.copy(exportState = ExportUiState.Exporting(ExportProgress(0f, "Preparing export..."))) }
            val result = videoExporter.exportProject(proj) { progress ->
                _uiState.update { it.copy(exportState = ExportUiState.Exporting(progress)) }
            }
            when (result) {
                is ExportResult.Success -> {
                    _uiState.update { it.copy(exportState = ExportUiState.Completed(result.outputUri, result.fileName)) }
                }
                is ExportResult.Error -> {
                    _uiState.update { it.copy(exportState = ExportUiState.Failed(result.message)) }
                }
                ExportResult.Cancelled -> {
                    _uiState.update { it.copy(exportState = ExportUiState.Idle) }
                }
            }
        }
    }

    fun cancelExport() {
        exportJob?.cancel()
        exportJob = null
        _uiState.update { it.copy(exportState = ExportUiState.Idle) }
    }

    fun resetExportState() {
        _uiState.update { it.copy(exportState = ExportUiState.Idle) }
    }

    fun onPlaybackPositionChanged(posMs: Long) {
        _uiState.update { it.copy(currentPositionMs = posMs) }
    }

    fun onPlaybackStateChanged(playing: Boolean) {
        _uiState.update { it.copy(isPlaying = playing) }
    }

    fun onPreviewError(msg: String) {
        _uiState.update { it.copy(errorMessage = msg) }
    }

    fun clearMessages() {
        _uiState.update { it.copy(errorMessage = null, infoMessage = null) }
    }

    private fun pushBeatUndo() {
        val current = _uiState.value.project?.beatMarkers ?: return
        beatUndoStack.addLast(current)
        if (beatUndoStack.size > 20) beatUndoStack.removeFirst()
    }

    private fun updateAndSaveProject(transform: (VexelProject) -> VexelProject) {
        val current = _uiState.value.project ?: return
        val updated = transform(current)
        _uiState.update { it.copy(project = updated) }
        viewModelScope.launch {
            projectRepository.saveProject(updated)
        }
    }

    class Factory(
        private val projectId: String,
        private val repository: ProjectRepository,
        private val metadataHelper: MediaMetadataHelper,
        private val audioAnalyzer: AudioAnalyzer,
        private val videoExporter: VexelVideoExporter
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return EditorViewModel(
                projectId = projectId,
                projectRepository = repository,
                metadataHelper = metadataHelper,
                audioAnalyzer = audioAnalyzer,
                videoExporter = videoExporter
            ) as T
        }
    }
}
