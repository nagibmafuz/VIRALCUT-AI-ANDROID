package com.viralcut.ai.feature.projects

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.viralcut.ai.core.common.model.MediaSourceType
import com.viralcut.ai.core.common.model.ProjectStatus
import com.viralcut.ai.core.common.model.VideoProject
import com.viralcut.ai.core.common.util.TimeAndFormatters
import com.viralcut.ai.core.designsystem.component.EmptyStateCard
import com.viralcut.ai.core.designsystem.component.SectionHeader
import com.viralcut.ai.core.designsystem.component.StatusBadge
import com.viralcut.ai.core.designsystem.component.ViralCutCard
import com.viralcut.ai.core.designsystem.theme.ViralCutColors

@Composable
fun ProjectsRoute(
    onOpenProject: (String) -> Unit,
    viewModel: ProjectsViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var renameTarget by remember { mutableStateOf<VideoProject?>(null) }
    var renameText by remember { mutableStateOf("") }
    var deleteTarget by remember { mutableStateOf<VideoProject?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            SectionHeader(
                title = "My Projects",
                subtitle = "Persistent Room workspace projects & export history"
            )
        }

        item {
            OutlinedTextField(
                value = state.query,
                onValueChange = viewModel::onQueryChanged,
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("Search projects by name...") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                singleLine = true
            )
        }

        if (state.projects.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.Folder,
                    title = "No matching projects",
                    message = "Projects you create from local videos or YouTube metadata will appear here."
                )
            }
        } else {
            items(state.projects, key = { it.project.id }) { item ->
                val project = item.project
                ViralCutCard(
                    modifier = Modifier.clickable { onOpenProject(project.id) }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = project.name,
                                style = MaterialTheme.typography.titleMedium,
                                color = ViralCutColors.TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Modified ${TimeAndFormatters.formatTimestampDate(project.updatedAtMs)}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = ViralCutColors.TextSecondary
                            )
                        }

                        StatusBadge(
                            label = project.status.name.replace('_', ' '),
                            accentColor = when (project.status) {
                                ProjectStatus.READY_FOR_EDIT, ProjectStatus.EXPORTED -> ViralCutColors.SuccessGreen
                                ProjectStatus.SOURCE_MISSING, ProjectStatus.FAILED -> ViralCutColors.ErrorRed
                                else -> ViralCutColors.WarningAmber
                            }
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = buildString {
                            append("Duration: ")
                            append(TimeAndFormatters.formatDurationMs(project.durationMs))
                            append(" • Layout: ")
                            append(project.layoutPreset.displayName)
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = ViralCutColors.TextSecondary
                    )

                    if (project.sourceType == MediaSourceType.LOCAL_FILE && !item.isSourceAccessible) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Rounded.Warning,
                                contentDescription = null,
                                tint = ViralCutColors.ErrorRed,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Source file inaccessible or permission revoked. Open project to re-link.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = ViralCutColors.ErrorRed
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        IconButton(onClick = {
                            renameTarget = project
                            renameText = project.name
                        }) {
                            Icon(
                                Icons.Rounded.Edit,
                                contentDescription = "Rename",
                                tint = ViralCutColors.TextSecondary
                            )
                        }
                        IconButton(onClick = { viewModel.duplicateProject(project.id) }) {
                            Icon(
                                Icons.Rounded.ContentCopy,
                                contentDescription = "Duplicate",
                                tint = ViralCutColors.TextSecondary
                            )
                        }
                        IconButton(onClick = { deleteTarget = project }) {
                            Icon(
                                Icons.Rounded.Delete,
                                contentDescription = "Delete",
                                tint = ViralCutColors.ErrorRed
                            )
                        }
                    }
                }
            }
        }

        if (state.exports.isNotEmpty()) {
            item {
                Spacer(modifier = Modifier.height(8.dp))
                SectionHeader(
                    title = "Export History",
                    subtitle = "All validated MP4 files exported from your projects"
                )
            }
            items(state.exports, key = { it.id }) { export ->
                ViralCutCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Rounded.History,
                            contentDescription = null,
                            tint = ViralCutColors.SuccessGreen
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = export.fileName,
                                style = MaterialTheme.typography.titleMedium,
                                color = ViralCutColors.TextPrimary
                            )
                            Text(
                                text = "${export.resolutionLabel} • ${TimeAndFormatters.formatDurationMs(export.durationMs)}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = ViralCutColors.TextSecondary
                            )
                        }
                    }
                }
            }
        }
    }

    renameTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text("Rename Project") },
            text = {
                OutlinedTextField(
                    value = renameText,
                    onValueChange = { renameText = it },
                    singleLine = true,
                    label = { Text("Project name") }
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.renameProject(target.id, renameText)
                        renameTarget = null
                    }
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("Delete Project?") },
            text = { Text("This removes '${target.name}' and its saved clip metadata from the local database.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteProject(target.id)
                        deleteTarget = null
                    }
                ) {
                    Text("Delete", color = ViralCutColors.ErrorRed)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}
