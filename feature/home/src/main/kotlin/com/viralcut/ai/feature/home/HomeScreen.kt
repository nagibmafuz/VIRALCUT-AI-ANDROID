package com.viralcut.ai.feature.home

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
import androidx.compose.material.icons.rounded.AddCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.viralcut.ai.core.common.model.ProcessingMode
import com.viralcut.ai.core.common.model.ProjectStatus
import com.viralcut.ai.core.common.util.TimeAndFormatters
import com.viralcut.ai.core.designsystem.component.EmptyStateCard
import com.viralcut.ai.core.designsystem.component.SectionHeader
import com.viralcut.ai.core.designsystem.component.StatusBadge
import com.viralcut.ai.core.designsystem.component.ViralCutCard
import com.viralcut.ai.core.designsystem.theme.ViralCutColors

@Composable
fun HomeRoute(
    onNewProjectClick: () -> Unit,
    onPasteYouTubeLinkClick: () -> Unit,
    onImportVideoClick: () -> Unit,
    onOpenProject: (String) -> Unit,
    onOpenModels: () -> Unit,
    viewModel: HomeViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            ViralCutCard(borderColor = ViralCutColors.ElectricViolet.copy(alpha = 0.6f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "VIRALCUT AI",
                            style = MaterialTheme.typography.labelMedium,
                            color = ViralCutColors.SoftLilac
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Creator Studio",
                            style = MaterialTheme.typography.headlineMedium,
                            color = ViralCutColors.TextPrimary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "On-device short-form clipping workspace",
                            style = MaterialTheme.typography.bodyMedium,
                            color = ViralCutColors.TextSecondary
                        )
                    }
                    StatusBadge(
                        label = if (state.processingMode == ProcessingMode.LOCAL_AI) {
                            "Local AI Mode"
                        } else {
                            "Cloud Mode"
                        },
                        accentColor = if (state.processingMode == ProcessingMode.LOCAL_AI) {
                            ViralCutColors.SuccessGreen
                        } else {
                            ViralCutColors.CyanAccent
                        }
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                Button(
                    onClick = onNewProjectClick,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ViralCutColors.ElectricViolet
                    )
                ) {
                    Icon(Icons.Rounded.AddCircle, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("New Project")
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    FilledTonalButton(
                        onClick = onImportVideoClick,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            Icons.Rounded.UploadFile,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Import Video")
                    }

                    OutlinedButton(
                        onClick = onPasteYouTubeLinkClick,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            Icons.Rounded.Link,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("YouTube Link")
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ViralCutCard(
                    modifier = Modifier
                        .weight(1f)
                        .clickable { onOpenModels() }
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Rounded.SmartToy,
                            contentDescription = null,
                            tint = ViralCutColors.SoftLilac
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "AI Models",
                            style = MaterialTheme.typography.titleMedium,
                            color = ViralCutColors.TextPrimary
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "${state.installedModelsCount} / ${state.totalCatalogModelsCount} installed",
                        style = MaterialTheme.typography.bodyLarge,
                        color = ViralCutColors.TextPrimary
                    )
                    Text(
                        text = "Tap to inspect catalog",
                        style = MaterialTheme.typography.bodyMedium,
                        color = ViralCutColors.TextSecondary
                    )
                }

                ViralCutCard(modifier = Modifier.weight(1f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Rounded.Storage,
                                contentDescription = null,
                                tint = ViralCutColors.CyanAccent
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Storage",
                                style = MaterialTheme.typography.titleMedium,
                                color = ViralCutColors.TextPrimary
                            )
                        }
                        IconButton(
                            onClick = { viewModel.refreshStorage() },
                            modifier = Modifier.size(24.dp)
                        ) {
                            Icon(
                                Icons.Rounded.Refresh,
                                contentDescription = "Refresh storage",
                                tint = ViralCutColors.TextSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = TimeAndFormatters.formatBytes(state.storageStatus?.availableBytes),
                        style = MaterialTheme.typography.bodyLarge,
                        color = ViralCutColors.TextPrimary
                    )
                    Text(
                        text = "Free on device",
                        style = MaterialTheme.typography.bodyMedium,
                        color = ViralCutColors.TextSecondary
                    )
                }
            }
        }

        item {
            SectionHeader(
                title = "Recent Projects",
                subtitle = "Stored locally in Room database"
            )
        }

        if (state.recentProjects.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.Folder,
                    title = "No projects yet",
                    message = "Import a local MP4/MOV/MKV video or validate a YouTube URL to create your first project."
                )
            }
        } else {
            items(state.recentProjects, key = { it.id }) { project ->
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
                                text = buildString {
                                    append(project.sourceType.name.replace('_', ' '))
                                    if (project.durationMs != null) {
                                        append(" • ")
                                        append(TimeAndFormatters.formatDurationMs(project.durationMs))
                                    }
                                    if (project.width != null && project.height != null) {
                                        append(" • ")
                                        append(TimeAndFormatters.formatResolution(project.width, project.height))
                                    }
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = ViralCutColors.TextSecondary
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        StatusBadge(
                            label = project.status.name.replace('_', ' '),
                            accentColor = when (project.status) {
                                ProjectStatus.READY_FOR_EDIT, ProjectStatus.EXPORTED -> ViralCutColors.SuccessGreen
                                ProjectStatus.SOURCE_MISSING, ProjectStatus.FAILED -> ViralCutColors.ErrorRed
                                ProjectStatus.DRAFT -> ViralCutColors.WarningAmber
                                else -> ViralCutColors.CyanAccent
                            }
                        )
                        Icon(
                            Icons.Rounded.ChevronRight,
                            contentDescription = null,
                            tint = ViralCutColors.TextSecondary
                        )
                    }
                }
            }
        }

        item {
            SectionHeader(
                title = "Processing Queue",
                subtitle = "Background tasks tracked in local database"
            )
        }

        if (state.activeJobs.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.Schedule,
                    title = "Queue is idle",
                    message = "No active analysis or export jobs are running."
                )
            }
        } else {
            items(state.activeJobs, key = { it.id }) { job ->
                ViralCutCard {
                    Text(
                        text = "${job.stage} (${job.progressPercent}%)",
                        style = MaterialTheme.typography.titleMedium,
                        color = ViralCutColors.TextPrimary
                    )
                    job.errorMessage?.let { err ->
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = err,
                            style = MaterialTheme.typography.bodyMedium,
                            color = ViralCutColors.ErrorRed
                        )
                    }
                }
            }
        }

        item {
            SectionHeader(
                title = "Export History",
                subtitle = "Validated MP4 outputs saved to MediaStore"
            )
        }

        if (state.recentExports.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.History,
                    title = "No exports yet",
                    message = "Completed MP4 exports will appear here once Phase 2 rendering is triggered on a project."
                )
            }
        } else {
            items(state.recentExports, key = { it.id }) { export ->
                ViralCutCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Rounded.Movie,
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
                                text = "${export.resolutionLabel} • ${TimeAndFormatters.formatDurationMs(export.durationMs)} • ${TimeAndFormatters.formatBytes(export.fileSizeBytes)}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = ViralCutColors.TextSecondary
                            )
                        }
                    }
                }
            }
        }
    }
}
