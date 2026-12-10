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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.viralcut.ai.core.modelmanager.ModelInstallStatus

@Composable
fun ModelsRoute(
    viewModel: ModelsViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            SectionHeader(
                title = "Local AI Model Center",
                subtitle = "On-device model catalog, RAM/storage checks & sequential loading policy"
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
                            text = "Device Hardware Readiness",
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
                    text = "Free Storage: ${TimeAndFormatters.formatBytes(state.storageStatus?.availableBytes)} • " +
                        "Models Used: ${TimeAndFormatters.formatBytes(state.storageStatus?.modelsBytes)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = ViralCutColors.TextSecondary
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Models are loaded sequentially and unloaded after each stage to prevent OOM. No models are bundled inside the APK.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = ViralCutColors.TextSecondary
                )
            }
        }

        state.storageWarningMessage?.let { warning ->
            item {
                ViralCutCard(borderColor = ViralCutColors.CyanAccent) {
                    Text(
                        text = warning,
                        style = MaterialTheme.typography.bodyMedium,
                        color = ViralCutColors.TextPrimary
                    )
                }
            }
        }

        items(state.models, key = { it.id }) { model ->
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
                        label = if (model.status == ModelInstallStatus.INSTALLED) {
                            "Installed"
                        } else {
                            "Not Installed"
                        },
                        accentColor = if (model.status == ModelInstallStatus.INSTALLED) {
                            ViralCutColors.SuccessGreen
                        } else {
                            ViralCutColors.WarningAmber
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
                    text = "Est. Download: ${TimeAndFormatters.formatBytes(model.downloadSizeBytes)} • " +
                        "RAM Est.: ${model.requiredRamMb} MB",
                    style = MaterialTheme.typography.bodyMedium,
                    color = ViralCutColors.TextSecondary
                )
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
                    text = "Source: ${model.officialRepoUrl}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = ViralCutColors.CyanAccent
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Status: ${model.status.label}",
                    style = MaterialTheme.typography.labelMedium,
                    color = ViralCutColors.WarningAmber
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedButton(
                    onClick = { viewModel.checkCompatibilityForModel(model) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Check Device Compatibility & Storage")
                }
            }
        }
    }
}
