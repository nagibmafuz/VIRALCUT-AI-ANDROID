package com.viralcut.ai.feature.models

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
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.viralcut.ai.core.common.util.TimeAndFormatters
import com.viralcut.ai.core.designsystem.component.SectionHeader
import com.viralcut.ai.core.designsystem.component.StatusBadge
import com.viralcut.ai.core.designsystem.component.ViralCutCard
import com.viralcut.ai.core.designsystem.theme.ViralCutColors
import com.viralcut.ai.core.modelmanager.CompatibilityStatus
import com.viralcut.ai.core.modelmanager.ManagedAiModel
import com.viralcut.ai.core.modelmanager.ModelInstallStatus

@Composable
fun ModelsRoute(
    viewModel: ModelsViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var deleteConfirmTarget by remember { mutableStateOf<ManagedAiModel?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            SectionHeader(
                title = "Local AI Model Center",
                subtitle = "Download verified models locally, check device compatibility & manage storage"
            )
        }

        item {
            ViralCutCard(borderColor = ViralCutColors.ElectricViolet.copy(alpha = 0.5f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Rounded.Memory,
                            contentDescription = null,
                            tint = ViralCutColors.CyanAccent
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Device Hardware & Storage",
                            style = MaterialTheme.typography.titleMedium,
                            color = ViralCutColors.TextPrimary
                        )
                    }
                    IconButton(onClick = { viewModel.refreshDiagnostics() }) {
                        Icon(
                            Icons.Rounded.Refresh,
                            contentDescription = "Refresh diagnostics",
                            tint = ViralCutColors.TextSecondary
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Total RAM: ${TimeAndFormatters.formatBytes(state.memoryInfo?.totalRamBytes)} • " +
                        "Available RAM: ${TimeAndFormatters.formatBytes(state.memoryInfo?.availableRamBytes)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = ViralCutColors.TextPrimary
                )
                Text(
                    text = "Available Storage: ${TimeAndFormatters.formatBytes(state.storageStatus?.availableBytes)} • " +
                        "Models Used: ${TimeAndFormatters.formatBytes(state.storageStatus?.modelsBytes)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = ViralCutColors.TextSecondary
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Models are downloaded over HTTPS, verified by format header & SHA-256, and loaded sequentially.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = ViralCutColors.TextSecondary
                )
            }
        }

        state.runtimeNotice?.let { notice ->
            item {
                ViralCutCard(borderColor = ViralCutColors.CyanAccent) {
                    Text(
                        text = notice,
                        style = MaterialTheme.typography.bodyMedium,
                        color = ViralCutColors.TextPrimary
                    )
                }
            }
        }

        items(state.items, key = { it.model.id }) { item ->
            val model = item.model
            val compat = item.compatibility
            val storageCheck = item.storageCheck

            val compatColor = when (compat.status) {
                CompatibilityStatus.COMPATIBLE -> ViralCutColors.SuccessGreen
                CompatibilityStatus.COMPATIBLE_WITH_WARNING -> ViralCutColors.WarningAmber
                CompatibilityStatus.NOT_COMPATIBLE -> ViralCutColors.ErrorRed
            }

            ViralCutCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            Icons.Rounded.SmartToy,
                            contentDescription = null,
                            tint = ViralCutColors.SoftLilac
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = model.name,
                                style = MaterialTheme.typography.titleMedium,
                                color = ViralCutColors.TextPrimary
                            )
                            Text(
                                text = model.category.displayName,
                                style = MaterialTheme.typography.labelMedium,
                                color = ViralCutColors.SoftLilac
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    StatusBadge(
                        label = when (model.status) {
                            ModelInstallStatus.INSTALLED -> "Installed"
                            ModelInstallStatus.DOWNLOADING -> "${model.progressPercent}%"
                            ModelInstallStatus.PAUSED -> "Paused"
                            ModelInstallStatus.FAILED -> "Failed"
                            ModelInstallStatus.CATALOG_ONLY -> "Bundle Pending"
                            ModelInstallStatus.NOT_INSTALLED -> "Not Installed"
                        },
                        accentColor = when (model.status) {
                            ModelInstallStatus.INSTALLED -> ViralCutColors.SuccessGreen
                            ModelInstallStatus.DOWNLOADING -> ViralCutColors.CyanAccent
                            ModelInstallStatus.FAILED -> ViralCutColors.ErrorRed
                            else -> ViralCutColors.WarningAmber
                        }
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = model.purpose,
                    style = MaterialTheme.typography.bodyMedium,
                    color = ViralCutColors.TextPrimary
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Download Size: ${TimeAndFormatters.formatBytes(model.downloadSizeBytes)} • " +
                        "RAM Est.: ${model.requiredRamMb} MB",
                    style = MaterialTheme.typography.bodyMedium,
                    color = ViralCutColors.TextSecondary
                )
                if (model.installedSizeBytes != null) {
                    Text(
                        text = "Installed Size: ${TimeAndFormatters.formatBytes(model.installedSizeBytes)}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = ViralCutColors.SuccessGreen
                    )
                }
                Text(
                    text = "Languages: ${model.languageSupport}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = ViralCutColors.TextSecondary
                )
                Text(
                    text = "License: ${model.license}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = ViralCutColors.TextSecondary
                )
                Text(
                    text = "Compatibility: ${compat.status.label}",
                    style = MaterialTheme.typography.labelMedium,
                    color = compatColor
                )
                compat.reasons.forEach { reason ->
                    Text(
                        text = "• $reason",
                        style = MaterialTheme.typography.bodyMedium,
                        color = ViralCutColors.TextSecondary
                    )
                }
                Text(
                    text = if (storageCheck.hasEnoughSpace) {
                        "Storage: OK (${TimeAndFormatters.formatBytes(storageCheck.requiredBytes)} needed incl. 250 MB margin)"
                    } else {
                        "Storage: Insufficient (${TimeAndFormatters.formatBytes(storageCheck.requiredBytes)} needed)"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (storageCheck.hasEnoughSpace) {
                        ViralCutColors.TextSecondary
                    } else {
                        ViralCutColors.ErrorRed
                    }
                )

                model.errorMessage?.let { err ->
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = err,
                        style = MaterialTheme.typography.bodyMedium,
                        color = ViralCutColors.ErrorRed
                    )
                }

                if (model.status == ModelInstallStatus.DOWNLOADING || model.status == ModelInstallStatus.PAUSED) {
                    Spacer(modifier = Modifier.height(10.dp))
                    val total = item.liveMetrics?.totalBytes?.takeIf { it > 0L } ?: model.downloadSizeBytes
                    val downloaded = item.liveMetrics?.downloadedBytes ?: model.downloadedBytes
                    val speed = item.liveMetrics?.speedBytesPerSec ?: 0L
                    LinearProgressIndicator(
                        progress = { (model.progressPercent / 100f).coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = buildString {
                            append("${model.progressPercent}% • ")
                            append("${TimeAndFormatters.formatBytes(downloaded)} / ${TimeAndFormatters.formatBytes(total)}")
                            if (speed > 0L && model.status == ModelInstallStatus.DOWNLOADING) {
                                append(" • ${TimeAndFormatters.formatBytes(speed)}/s")
                            }
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = ViralCutColors.CyanAccent
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                when (model.status) {
                    ModelInstallStatus.NOT_INSTALLED -> {
                        Button(
                            onClick = { viewModel.startOrResumeDownload(model) },
                            enabled = model.isDownloadable &&
                                compat.status != CompatibilityStatus.NOT_COMPATIBLE &&
                                storageCheck.hasEnoughSpace,
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ViralCutColors.ElectricViolet
                            )
                        ) {
                            Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Download (${TimeAndFormatters.formatBytes(model.downloadSizeBytes)})")
                        }
                    }

                    ModelInstallStatus.DOWNLOADING -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilledTonalButton(
                                onClick = { viewModel.pauseDownload(model.id) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Rounded.Pause, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Pause")
                            }
                            OutlinedButton(
                                onClick = { viewModel.cancelDownload(model.id) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Rounded.Cancel, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Cancel")
                            }
                        }
                    }

                    ModelInstallStatus.PAUSED -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = { viewModel.startOrResumeDownload(model) },
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = ViralCutColors.ElectricViolet
                                )
                            ) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Resume")
                            }
                            OutlinedButton(
                                onClick = { viewModel.cancelDownload(model.id) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Rounded.Cancel, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Cancel")
                            }
                        }
                    }

                    ModelInstallStatus.FAILED -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = { viewModel.startOrResumeDownload(model) },
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = ViralCutColors.ElectricViolet
                                )
                            ) {
                                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Retry")
                            }
                            OutlinedButton(
                                onClick = { viewModel.cancelDownload(model.id) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Rounded.Cancel, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Cancel")
                            }
                        }
                    }

                    ModelInstallStatus.INSTALLED -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { viewModel.testRuntimeAdapter(model) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Rounded.Verified, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Runtime Status")
                            }
                            OutlinedButton(
                                onClick = { deleteConfirmTarget = model },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    Icons.Rounded.Delete,
                                    contentDescription = null,
                                    tint = ViralCutColors.ErrorRed,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Delete", color = ViralCutColors.ErrorRed)
                            }
                        }
                    }

                    ModelInstallStatus.CATALOG_ONLY -> {
                        OutlinedButton(
                            onClick = {},
                            enabled = false,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Multi-File Runtime Bundle Pending")
                        }
                    }
                }
            }
        }
    }

    deleteConfirmTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteConfirmTarget = null },
            title = { Text("Delete Model File?") },
            text = {
                Text(
                    "Remove '${target.name}' (${TimeAndFormatters.formatBytes(target.installedSizeBytes)}) " +
                        "from device storage? You can re-download it later."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteModel(target)
                        deleteConfirmTarget = null
                    }
                ) {
                    Text("Delete", color = ViralCutColors.ErrorRed)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteConfirmTarget = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}
