package com.vexel.studio.ui.export

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.vexel.studio.domain.model.ExportFps
import com.vexel.studio.domain.model.ExportQuality
import com.vexel.studio.domain.model.ExportResolution
import com.vexel.studio.domain.model.ExportSettings
import com.vexel.studio.domain.timeline.TimelineCalculator
import com.vexel.studio.ui.editor.ExportUiState
import com.vexel.studio.ui.theme.VexelColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExportSheet(
    exportSettings: ExportSettings,
    clipDurationMs: Long,
    exportState: ExportUiState,
    onUpdateSettings: (ExportResolution?, ExportFps?, ExportQuality?) -> Unit,
    onStartExport: () -> Unit,
    onCancelExport: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current

    ModalBottomSheet(
        onDismissRequest = {
            if (exportState !is ExportUiState.Exporting) onDismiss()
        },
        containerColor = VexelColors.SurfaceCard
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp)
        ) {
            Text(
                text = "Export Video",
                style = MaterialTheme.typography.titleLarge
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Estimated Duration: ${TimelineCalculator.formatDurationMs(clipDurationMs)} • Output: MP4 (H.264 + AAC)",
                style = MaterialTheme.typography.labelMedium
            )

            Spacer(modifier = Modifier.height(16.dp))

            when (exportState) {
                is ExportUiState.Idle, is ExportUiState.Failed -> {
                    if (exportState is ExportUiState.Failed) {
                        Text(
                            text = "Error: ${exportState.message}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = VexelColors.Accent
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                    }

                    Text("Resolution", style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ExportResolution.entries.forEach { res ->
                            MonochromeChip(
                                label = res.label,
                                selected = exportSettings.resolution == res,
                                onClick = { onUpdateSettings(res, null, null) }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Text("Frame Rate", style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ExportFps.entries.forEach { fps ->
                            MonochromeChip(
                                label = fps.label,
                                selected = exportSettings.fps == fps,
                                onClick = { onUpdateSettings(null, fps, null) }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Text("Quality", style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ExportQuality.entries.forEach { q ->
                            MonochromeChip(
                                label = q.label,
                                selected = exportSettings.quality == q,
                                onClick = { onUpdateSettings(null, null, q) }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(20.dp))
                    Button(
                        onClick = onStartExport,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = VexelColors.Accent,
                            contentColor = VexelColors.MainBackground
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Start Export to Movies/Vexel",
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(vertical = 4.dp)
                        )
                    }
                }

                is ExportUiState.Exporting -> {
                    val pct = (exportState.progress.progress * 100).toInt().coerceIn(0, 100)
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = exportState.progress.statusMessage,
                            style = MaterialTheme.typography.bodyMedium,
                            color = VexelColors.SecondaryText
                        )
                        Text(
                            text = "$pct%",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    LinearProgressIndicator(
                        progress = { exportState.progress.progress.coerceIn(0f, 1f) },
                        color = VexelColors.Accent,
                        trackColor = VexelColors.Border,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                    )
                    Spacer(modifier = Modifier.height(20.dp))
                    OutlinedButton(
                        onClick = onCancelExport,
                        border = BorderStroke(1.dp, VexelColors.Border),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Cancel Export", color = VexelColors.PrimaryText)
                    }
                }

                is ExportUiState.Completed -> {
                    Text(
                        text = "Export Complete",
                        style = MaterialTheme.typography.titleMedium,
                        color = VexelColors.PrimaryText
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Saved to Movies/Vexel/${exportState.fileName}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = VexelColors.SecondaryText
                    )
                    Spacer(modifier = Modifier.height(18.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Button(
                            onClick = {
                                val playIntent = Intent(Intent.ACTION_VIEW).apply {
                                    setDataAndType(exportState.outputUri, "video/mp4")
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                runCatching { context.startActivity(playIntent) }
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = VexelColors.Accent,
                                contentColor = VexelColors.MainBackground
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Play Result")
                        }
                        OutlinedButton(
                            onClick = {
                                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "video/mp4"
                                    putExtra(Intent.EXTRA_STREAM, exportState.outputUri)
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                runCatching {
                                    context.startActivity(Intent.createChooser(shareIntent, "Share VEXEL Video"))
                                }
                            },
                            border = BorderStroke(1.dp, VexelColors.Border),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Share", color = VexelColors.PrimaryText)
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
private fun MonochromeChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label) },
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = VexelColors.Accent,
            selectedLabelColor = VexelColors.MainBackground,
            containerColor = VexelColors.ElevatedSurface,
            labelColor = VexelColors.SecondaryText
        ),
        border = FilterChipDefaults.filterChipBorder(
            enabled = true,
            selected = selected,
            borderColor = VexelColors.Border,
            selectedBorderColor = VexelColors.Accent
        )
    )
}
