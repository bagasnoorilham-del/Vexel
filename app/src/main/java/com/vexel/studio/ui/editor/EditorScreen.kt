package com.vexel.studio.ui.editor

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.VideoFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vexel.studio.domain.model.AudioTrackConfig
import com.vexel.studio.domain.model.BeatMarker
import com.vexel.studio.domain.model.MediaClip
import com.vexel.studio.domain.model.MediaType
import com.vexel.studio.domain.timeline.TimelineCalculator
import com.vexel.studio.media.preview.VexelPreviewGLView
import com.vexel.studio.ui.effects.EffectsPanel
import com.vexel.studio.ui.export.ExportSheet
import com.vexel.studio.ui.theme.VexelColors

@Composable
fun EditorScreen(
    viewModel: EditorViewModel,
    onBack: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val project = state.project
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var previewViewRef by remember { mutableStateOf<VexelPreviewGLView?>(null) }
    var showExportSheet by remember { mutableStateOf(false) }
    var showTrimDialog by remember { mutableStateOf(false) }

    val videoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            viewModel.importVideo(uri)
        }
    }

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            viewModel.importImage(uri)
        }
    }

    val audioPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            viewModel.importAudio(uri)
        }
    }

    DisposableEffect(lifecycleOwner, previewViewRef) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> {
                    previewViewRef?.pause()
                    previewViewRef?.onPause()
                }
                Lifecycle.Event.ON_RESUME -> {
                    previewViewRef?.onResume()
                }
                Lifecycle.Event.ON_DESTROY -> {
                    previewViewRef?.releaseResources()
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(VexelColors.MainBackground)
            .systemBarsPadding()
    ) {
        // Top App Bar
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                IconButton(onClick = {
                    previewViewRef?.pause()
                    onBack()
                }) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = VexelColors.PrimaryText
                    )
                }
                Text(
                    text = project?.name ?: "Editor",
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Button(
                onClick = {
                    previewViewRef?.pause()
                    showExportSheet = true
                },
                enabled = project?.clip != null,
                colors = ButtonDefaults.buttonColors(
                    containerColor = VexelColors.Accent,
                    contentColor = VexelColors.MainBackground,
                    disabledContainerColor = VexelColors.Disabled,
                    disabledContentColor = VexelColors.SecondaryText
                ),
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Text("Export", fontWeight = FontWeight.SemiBold)
            }
        }

        // Status / Error Banner
        state.errorMessage?.let { msg ->
            BannerMessage(text = msg, isError = true, onDismiss = { viewModel.clearMessages() })
        }
        state.infoMessage?.let { msg ->
            BannerMessage(text = msg, isError = false, onDismiss = { viewModel.clearMessages() })
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Video Preview Surface
            Surface(
                color = VexelColors.SurfaceCard,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, VexelColors.Border),
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 11f)
            ) {
                if (project?.clip == null) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(20.dp)
                    ) {
                        Text(
                            text = "Import Media to Start",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedButton(
                                onClick = { videoPicker.launch(arrayOf("video/*")) },
                                border = BorderStroke(1.dp, VexelColors.Border),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Default.VideoFile, contentDescription = null, tint = VexelColors.Accent)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Video", color = VexelColors.PrimaryText)
                            }
                            OutlinedButton(
                                onClick = { imagePicker.launch(arrayOf("image/*")) },
                                border = BorderStroke(1.dp, VexelColors.Border),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Default.Image, contentDescription = null, tint = VexelColors.Accent)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Photo", color = VexelColors.PrimaryText)
                            }
                        }
                    }
                } else {
                    Box(modifier = Modifier.fillMaxSize()) {
                        AndroidView(
                            factory = { ctx ->
                                VexelPreviewGLView(ctx).apply {
                                    setCallbacks(
                                        onPositionChanged = { viewModel.onPlaybackPositionChanged(it) },
                                        onPlaybackStateChanged = { viewModel.onPlaybackStateChanged(it) },
                                        onError = { viewModel.onPreviewError(it) }
                                    )
                                    previewViewRef = this
                                }
                            },
                            update = { glView ->
                                glView.setMedia(project.clip, project.audioTrack)
                                glView.updateEffects(project.beatMarkers, project.effectParameters)
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }

            // Playback & Media Import Bar
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = {
                            val pv = previewViewRef ?: return@IconButton
                            if (state.isPlaying) pv.pause() else pv.play()
                        },
                        enabled = project?.clip != null
                    ) {
                        Icon(
                            imageVector = if (state.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = "Play or Pause",
                            tint = if (project?.clip != null) VexelColors.PrimaryText else VexelColors.Disabled
                        )
                    }
                    val totalMs = project?.clip?.effectiveDurationMs ?: 0L
                    Text(
                        text = "${TimelineCalculator.formatDurationMs(state.currentPositionMs)} / ${TimelineCalculator.formatDurationMs(totalMs)}",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    IconButton(onClick = { videoPicker.launch(arrayOf("video/*")) }) {
                        Icon(Icons.Default.VideoFile, contentDescription = "Change Video", tint = VexelColors.SecondaryText)
                    }
                    IconButton(onClick = { imagePicker.launch(arrayOf("image/*")) }) {
                        Icon(Icons.Default.Image, contentDescription = "Change Photo", tint = VexelColors.SecondaryText)
                    }
                    IconButton(onClick = { audioPicker.launch(arrayOf("audio/*")) }) {
                        Icon(Icons.Default.AudioFile, contentDescription = "Import Music", tint = VexelColors.SecondaryText)
                    }
                    IconButton(
                        onClick = { showTrimDialog = true },
                        enabled = project?.clip != null
                    ) {
                        Icon(
                            Icons.Default.ContentCut,
                            contentDescription = "Trim & Volume",
                            tint = if (project?.clip != null) VexelColors.SecondaryText else VexelColors.Disabled
                        )
                    }
                }
            }

            // Timeline + Waveform + Beat Markers
            TimelineSection(
                clip = project?.clip,
                audioTrack = project?.audioTrack,
                beatMarkers = project?.beatMarkers ?: emptyList(),
                currentPositionMs = state.currentPositionMs,
                isAnalyzingAudio = state.isAnalyzingAudio,
                onScrub = { targetMs -> previewViewRef?.seekTo(targetMs) },
                onMarkBeat = { viewModel.markBeatAtCurrentPosition() },
                onUndoBeat = { viewModel.undoBeatMarkers() },
                onClearBeats = { viewModel.clearAllBeats() },
                onDeleteBeat = { viewModel.deleteBeatMarker(it) }
            )

            // Effects Panel
            if (project != null) {
                EffectsPanel(
                    selectedPresetPreview = state.selectedPresetPreview,
                    activePresetId = project.activePresetId,
                    effectParameters = project.effectParameters,
                    onSelectPreset = { viewModel.selectPresetForPreview(it) },
                    onApplyEffect = { viewModel.applySelectedPreset() },
                    onIntensityChange = { viewModel.updateEffectIntensity(it) },
                    onSpeedChange = { viewModel.updateEffectSpeed(it) },
                    onToggleBeatSync = { viewModel.toggleBeatSync(it) },
                    onReset = { viewModel.resetEffectParameters() }
                )
            }
        }
    }

    if (showExportSheet && project != null) {
        ExportSheet(
            exportSettings = project.exportSettings,
            clipDurationMs = project.clip?.effectiveDurationMs ?: 0L,
            exportState = state.exportState,
            onUpdateSettings = { res, fps, q -> viewModel.updateExportSettings(res, fps, q) },
            onStartExport = { viewModel.startExport() },
            onCancelExport = { viewModel.cancelExport() },
            onDismiss = {
                viewModel.resetExportState()
                showExportSheet = false
            }
        )
    }

    if (showTrimDialog && project?.clip != null) {
        ClipAndAudioSettingsDialog(
            clip = project.clip,
            audioTrack = project.audioTrack,
            onUpdateImageDuration = { viewModel.updateImageDuration(it) },
            onUpdateClipTrim = { s, e -> viewModel.updateClipTrim(s, e) },
            onUpdateAudioVolume = { viewModel.updateAudioVolume(it) },
            onDismiss = { showTrimDialog = false }
        )
    }
}

@Composable
private fun TimelineSection(
    clip: MediaClip?,
    audioTrack: AudioTrackConfig?,
    beatMarkers: List<BeatMarker>,
    currentPositionMs: Long,
    isAnalyzingAudio: Boolean,
    onScrub: (Long) -> Unit,
    onMarkBeat: () -> Unit,
    onUndoBeat: () -> Unit,
    onClearBeats: () -> Unit,
    onDeleteBeat: (String) -> Unit
) {
    val totalMs = clip?.effectiveDurationMs ?: 1L
    val progress = TimelineCalculator.positionToProgress(currentPositionMs, totalMs)

    Surface(
        color = VexelColors.TimelineBackground,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, VexelColors.Border),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "TIMELINE & BEATS (${beatMarkers.size})",
                    style = MaterialTheme.typography.labelMedium
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    IconButton(onClick = onUndoBeat, modifier = Modifier.size(32.dp)) {
                        Icon(
                            Icons.AutoMirrored.Filled.Undo,
                            contentDescription = "Undo Beat",
                            tint = VexelColors.SecondaryText,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(onClick = onClearBeats, modifier = Modifier.size(32.dp)) {
                        Icon(
                            Icons.Default.DeleteSweep,
                            contentDescription = "Clear Beats",
                            tint = VexelColors.SecondaryText,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Button(
                        onClick = onMarkBeat,
                        enabled = clip != null,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = VexelColors.ElevatedSurface,
                            contentColor = VexelColors.PrimaryText
                        ),
                        border = BorderStroke(1.dp, VexelColors.Border),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                    ) {
                        Icon(Icons.Default.GraphicEq, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("MARK BEAT", style = MaterialTheme.typography.labelMedium, color = VexelColors.PrimaryText)
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Video / Image Track Info
            Text(
                text = clip?.let { "${it.mediaType.name}: ${it.displayName}" } ?: "No Video / Photo Track",
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(6.dp))

            // Interactive Waveform + Beat Markers + Playhead Canvas
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(68.dp)
                    .background(VexelColors.SurfaceCard, RoundedCornerShape(10.dp))
                    .pointerInput(totalMs, clip) {
                        detectTapGestures { offset ->
                            if (clip != null) {
                                val p = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                                onScrub(TimelineCalculator.progressToPosition(p, totalMs))
                            }
                        }
                    }
                    .pointerInput(totalMs, clip) {
                        detectHorizontalDragGestures { change, _ ->
                            if (clip != null) {
                                change.consume()
                                val p = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                                onScrub(TimelineCalculator.progressToPosition(p, totalMs))
                            }
                        }
                    }
            ) {
                Canvas(modifier = Modifier.fillMaxSize().padding(horizontal = 6.dp, vertical = 8.dp)) {
                    val w = size.width
                    val h = size.height
                    val centerY = h / 2f

                    // Waveform bars
                    val peaks = audioTrack?.waveformPeaks.orEmpty()
                    if (peaks.isNotEmpty()) {
                        val barStep = w / peaks.size.toFloat()
                        peaks.forEachIndexed { idx, amp ->
                            val x = idx * barStep
                            val barH = (amp * h * 0.85f).coerceAtLeast(3f)
                            drawLine(
                                color = VexelColors.SecondaryText.copy(alpha = 0.65f),
                                start = Offset(x, centerY - barH / 2f),
                                end = Offset(x, centerY + barH / 2f),
                                strokeWidth = 2.5f
                            )
                        }
                    } else {
                        drawLine(
                            color = VexelColors.Border,
                            start = Offset(0f, centerY),
                            end = Offset(w, centerY),
                            strokeWidth = 2f
                        )
                    }

                    // Beat Markers
                    beatMarkers.forEach { marker ->
                        val bx = TimelineCalculator.positionToProgress(marker.timestampMs, totalMs) * w
                        drawLine(
                            color = VexelColors.Accent,
                            start = Offset(bx, 0f),
                            end = Offset(bx, h),
                            strokeWidth = 2.5f
                        )
                        drawCircle(
                            color = VexelColors.PrimaryText,
                            radius = 4f,
                            center = Offset(bx, 4f)
                        )
                    }

                    // Playhead Indicator
                    val px = progress * w
                    drawLine(
                        color = VexelColors.PrimaryText,
                        start = Offset(px, 0f),
                        end = Offset(px, h),
                        strokeWidth = 4f
                    )
                }

                if (isAnalyzingAudio) {
                    CircularProgressIndicator(
                        color = VexelColors.Accent,
                        modifier = Modifier
                            .size(20.dp)
                            .align(Alignment.Center)
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = audioTrack?.let { "Audio: ${it.displayName}" } ?: "No Audio Track (Tap audio icon to import)",
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (beatMarkers.isNotEmpty()) {
                    Text(
                        text = "Tap last beat to remove",
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.pointerInput(beatMarkers) {
                            detectTapGestures {
                                beatMarkers.lastOrNull()?.let { onDeleteBeat(it.id) }
                            }
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun BannerMessage(
    text: String,
    isError: Boolean,
    onDismiss: () -> Unit
) {
    Surface(
        color = if (isError) VexelColors.ElevatedSurface else VexelColors.SurfaceCard,
        border = BorderStroke(1.dp, if (isError) VexelColors.Accent else VexelColors.Border),
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = onDismiss) {
                Text("OK", color = VexelColors.Accent)
            }
        }
    }
}

@Composable
private fun ClipAndAudioSettingsDialog(
    clip: MediaClip,
    audioTrack: AudioTrackConfig?,
    onUpdateImageDuration: (Long) -> Unit,
    onUpdateClipTrim: (Long, Long) -> Unit,
    onUpdateAudioVolume: (Float) -> Unit,
    onDismiss: () -> Unit
) {
    var trimStart by remember { mutableStateOf(clip.trimStartMs.toFloat()) }
    var trimEnd by remember { mutableStateOf(clip.trimEndMs.toFloat()) }
    var photoDurationSec by remember { mutableStateOf((clip.durationMs / 1000f).coerceIn(1f, 30f)) }
    var audioVol by remember { mutableStateOf(audioTrack?.volume ?: 1f) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = VexelColors.ElevatedSurface,
        title = { Text("Clip & Audio Settings", color = VexelColors.PrimaryText) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (clip.mediaType == MediaType.IMAGE) {
                    Text("Photo Duration: ${photoDurationSec.toInt()}s", color = VexelColors.SecondaryText)
                    Slider(
                        value = photoDurationSec,
                        onValueChange = { photoDurationSec = it },
                        valueRange = 1f..30f,
                        colors = SliderDefaults.colors(
                            thumbColor = VexelColors.Accent,
                            activeTrackColor = VexelColors.Accent
                        )
                    )
                } else {
                    Text(
                        text = "Trim Start: ${TimelineCalculator.formatDurationMs(trimStart.toLong())}",
                        color = VexelColors.SecondaryText
                    )
                    Slider(
                        value = trimStart,
                        onValueChange = { trimStart = it.coerceAtMost(trimEnd - 200f) },
                        valueRange = 0f..clip.durationMs.toFloat().coerceAtLeast(200f),
                        colors = SliderDefaults.colors(
                            thumbColor = VexelColors.Accent,
                            activeTrackColor = VexelColors.Accent
                        )
                    )
                    Text(
                        text = "Trim End: ${TimelineCalculator.formatDurationMs(trimEnd.toLong())}",
                        color = VexelColors.SecondaryText
                    )
                    Slider(
                        value = trimEnd,
                        onValueChange = { trimEnd = it.coerceAtLeast(trimStart + 200f) },
                        valueRange = 0f..clip.durationMs.toFloat().coerceAtLeast(200f),
                        colors = SliderDefaults.colors(
                            thumbColor = VexelColors.Accent,
                            activeTrackColor = VexelColors.Accent
                        )
                    )
                }

                if (audioTrack != null) {
                    Text("Audio Volume: ${(audioVol * 100).toInt()}%", color = VexelColors.SecondaryText)
                    Slider(
                        value = audioVol,
                        onValueChange = { audioVol = it },
                        valueRange = 0f..1f,
                        colors = SliderDefaults.colors(
                            thumbColor = VexelColors.Accent,
                            activeTrackColor = VexelColors.Accent
                        )
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (clip.mediaType == MediaType.IMAGE) {
                    onUpdateImageDuration((photoDurationSec * 1000L).toLong())
                } else {
                    onUpdateClipTrim(trimStart.toLong(), trimEnd.toLong())
                }
                if (audioTrack != null) {
                    onUpdateAudioVolume(audioVol)
                }
                onDismiss()
            }) {
                Text("Apply", color = VexelColors.Accent)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = VexelColors.SecondaryText)
            }
        }
    )
}
