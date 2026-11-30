package com.vexel.studio.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vexel.studio.BuildConfig
import com.vexel.studio.domain.model.VexelProject
import com.vexel.studio.domain.timeline.TimelineCalculator
import com.vexel.studio.ui.components.VexelLogo
import com.vexel.studio.ui.theme.VexelColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    onOpenProject: (String) -> Unit,
    onOpenAbout: () -> Unit
) {
    val projects by viewModel.projects.collectAsStateWithLifecycle()
    var renameTarget by remember { mutableStateOf<VexelProject?>(null) }
    var renameInput by remember { mutableStateOf("") }
    var deleteTarget by remember { mutableStateOf<VexelProject?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(VexelColors.MainBackground)
            .systemBarsPadding()
            .padding(horizontal = 20.dp, vertical = 16.dp)
    ) {
        // Header
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                VexelLogo(size = 44.dp)
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = "VEXEL",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "v${BuildConfig.VERSION_NAME} • Studio",
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }

            IconButton(onClick = onOpenAbout) {
                Icon(
                    imageVector = Icons.Default.Info,
                    contentDescription = "About VEXEL",
                    tint = VexelColors.SecondaryText
                )
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // Primary Action Buttons
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Button(
                onClick = { viewModel.createProject(onCreated = onOpenProject) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = VexelColors.Accent,
                    contentColor = VexelColors.MainBackground
                ),
                shape = RoundedCornerShape(14.dp),
                contentPadding = PaddingValues(vertical = 14.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "New Project",
                    fontWeight = FontWeight.SemiBold
                )
            }

            OutlinedButton(
                onClick = { viewModel.refreshProjects() },
                border = BorderStroke(1.dp, VexelColors.Border),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = VexelColors.PrimaryText
                ),
                shape = RoundedCornerShape(14.dp),
                contentPadding = PaddingValues(vertical = 14.dp, horizontal = 16.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.History,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Recent Projects")
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        Text(
            text = "RECENT PROJECTS (${projects.size})",
            style = MaterialTheme.typography.labelMedium
        )

        Spacer(modifier = Modifier.height(12.dp))

        if (projects.isEmpty()) {
            EmptyProjectsState(
                onCreateNew = { viewModel.createProject(onCreated = onOpenProject) },
                modifier = Modifier.weight(1f)
            )
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                items(projects, key = { it.id }) { project ->
                    ProjectCard(
                        project = project,
                        onClick = { onOpenProject(project.id) },
                        onRename = {
                            renameTarget = project
                            renameInput = project.name
                        },
                        onDelete = { deleteTarget = project }
                    )
                }
            }
        }
    }

    renameTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            containerColor = VexelColors.ElevatedSurface,
            title = { Text("Rename Project", color = VexelColors.PrimaryText) },
            text = {
                OutlinedTextField(
                    value = renameInput,
                    onValueChange = { renameInput = it },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = VexelColors.Accent,
                        unfocusedBorderColor = VexelColors.Border,
                        focusedTextColor = VexelColors.PrimaryText,
                        unfocusedTextColor = VexelColors.PrimaryText
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.renameProject(target.id, renameInput)
                        renameTarget = null
                    }
                ) {
                    Text("Save", color = VexelColors.Accent)
                }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) {
                    Text("Cancel", color = VexelColors.SecondaryText)
                }
            }
        )
    }

    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            containerColor = VexelColors.ElevatedSurface,
            title = { Text("Delete Project", color = VexelColors.PrimaryText) },
            text = {
                Text(
                    text = "Delete \"${target.name}\"? Original media files on your device will not be affected.",
                    color = VexelColors.SecondaryText
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteProject(target.id)
                        deleteTarget = null
                    }
                ) {
                    Text("Delete", color = VexelColors.Accent)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) {
                    Text("Cancel", color = VexelColors.SecondaryText)
                }
            }
        )
    }
}

@Composable
private fun EmptyProjectsState(
    onCreateNew: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = VexelColors.SurfaceCard,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, VexelColors.Border),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .fillMaxSize()
                .padding(32.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(56.dp)
                    .background(VexelColors.ElevatedSurface, RoundedCornerShape(14.dp))
            ) {
                Icon(
                    imageVector = Icons.Default.Movie,
                    contentDescription = null,
                    tint = VexelColors.SecondaryText,
                    modifier = Modifier.size(28.dp)
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "No Projects Yet",
                style = MaterialTheme.typography.titleMedium
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Import a video or photo, sync beats to your music, and apply one-tap OpenGL effects.",
                style = MaterialTheme.typography.bodyMedium,
                color = VexelColors.SecondaryText
            )
            Spacer(modifier = Modifier.height(20.dp))
            OutlinedButton(
                onClick = onCreateNew,
                border = BorderStroke(1.dp, VexelColors.Border),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("Create First Project", color = VexelColors.Accent)
            }
        }
    }
}

@Composable
private fun ProjectCard(
    project: VexelProject,
    onClick: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit
) {
    val dateStr = remember(project.updatedAtMs) {
        SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault()).format(Date(project.updatedAtMs))
    }
    val durationText = project.clip?.let {
        TimelineCalculator.formatDurationMs(it.effectiveDurationMs)
    } ?: "Empty"

    Surface(
        color = VexelColors.SurfaceCard,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, VexelColors.Border),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(44.dp)
                    .background(VexelColors.ElevatedSurface, RoundedCornerShape(10.dp))
            ) {
                Icon(
                    imageVector = Icons.Default.Movie,
                    contentDescription = null,
                    tint = VexelColors.Accent,
                    modifier = Modifier.size(20.dp)
                )
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = project.name,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "$durationText • ${project.activePresetId.displayName} • $dateStr",
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            IconButton(onClick = onRename) {
                Icon(
                    imageVector = Icons.Default.Edit,
                    contentDescription = "Rename",
                    tint = VexelColors.SecondaryText,
                    modifier = Modifier.size(18.dp)
                )
            }
            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Default.DeleteOutline,
                    contentDescription = "Delete",
                    tint = VexelColors.SecondaryText,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}
