package com.viralcut.ai.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.viralcut.ai.core.common.model.ExportFrameRate
import com.viralcut.ai.core.common.model.ExportResolution
import com.viralcut.ai.core.common.model.ProcessingMode
import com.viralcut.ai.core.common.util.TimeAndFormatters
import com.viralcut.ai.core.designsystem.component.SectionHeader
import com.viralcut.ai.core.designsystem.component.ViralCutCard
import com.viralcut.ai.core.designsystem.theme.ViralCutColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsRoute(
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val prefs = state.preferences
    var apiKeyDraft by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            SectionHeader(
                title = "Settings",
                subtitle = "Processing modes, privacy controls, export defaults & cache"
            )
        }

        item {
            ViralCutCard {
                Text(
                    text = "AI Processing Mode",
                    style = MaterialTheme.typography.titleMedium,
                    color = ViralCutColors.TextPrimary
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Local AI avoids per-request API charges and keeps media on-device. Cloud AI requires explicit upload consent.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = ViralCutColors.TextSecondary
                )
                Spacer(modifier = Modifier.height(10.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = prefs.processingMode == ProcessingMode.LOCAL_AI,
                        onClick = { viewModel.setProcessingMode(ProcessingMode.LOCAL_AI) },
                        leadingIcon = { Icon(Icons.Rounded.CloudOff, contentDescription = null) },
                        label = { Text("Local AI Mode") }
                    )
                    FilterChip(
                        selected = prefs.processingMode == ProcessingMode.CLOUD_AI,
                        onClick = { viewModel.setProcessingMode(ProcessingMode.CLOUD_AI) },
                        leadingIcon = { Icon(Icons.Rounded.Cloud, contentDescription = null) },
                        label = { Text("Cloud AI (Optional)") }
                    )
                }

                if (prefs.processingMode == ProcessingMode.CLOUD_AI) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Explicit consent before any cloud upload",
                            style = MaterialTheme.typography.bodyMedium,
                            color = ViralCutColors.TextPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        Switch(
                            checked = prefs.cloudUploadConsentGranted,
                            onCheckedChange = viewModel::setCloudConsent
                        )
                    }
                }
            }
        }

        item {
            ViralCutCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Rounded.Security,
                        contentDescription = null,
                        tint = ViralCutColors.CyanAccent
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Optional YouTube Data API v3 Key",
                        style = MaterialTheme.typography.titleMedium,
                        color = ViralCutColors.TextPrimary
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = if (state.hasYouTubeApiKey) {
                        "Status: User API key configured locally (enables duration lookup via official YouTube Data API)."
                    } else {
                        "Status: Not set (oEmbed works without a key; duration lookup is optional)."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = ViralCutColors.TextSecondary
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = apiKeyDraft,
                    onValueChange = { apiKeyDraft = it },
                    label = { Text("Enter personal YouTube Data API key") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            viewModel.saveYouTubeApiKey(apiKeyDraft)
                            apiKeyDraft = ""
                        },
                        enabled = apiKeyDraft.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ViralCutColors.ElectricViolet
                        )
                    ) {
                        Text("Save Key")
                    }
                    if (state.hasYouTubeApiKey) {
                        OutlinedButton(onClick = { viewModel.saveYouTubeApiKey("") }) {
                            Text("Clear Key")
                        }
                    }
                }
            }
        }

        item {
            ViralCutCard {
                Text(
                    text = "Default Clip & Export Presets",
                    style = MaterialTheme.typography.titleMedium,
                    color = ViralCutColors.TextPrimary
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Clip Duration",
                    style = MaterialTheme.typography.labelMedium,
                    color = ViralCutColors.TextSecondary
                )
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(10, 20, 30, 40, 60).forEach { sec ->
                        FilterChip(
                            selected = prefs.defaultClipDurationSec == sec,
                            onClick = { viewModel.setDefaultClipDuration(sec) },
                            label = { Text("${sec}s") }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Export Resolution",
                    style = MaterialTheme.typography.labelMedium,
                    color = ViralCutColors.TextSecondary
                )
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ExportResolution.entries.forEach { res ->
                        FilterChip(
                            selected = prefs.defaultExportResolution == res,
                            onClick = { viewModel.setDefaultExportResolution(res) },
                            label = { Text(res.displayName) }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Frame Rate",
                    style = MaterialTheme.typography.labelMedium,
                    color = ViralCutColors.TextSecondary
                )
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ExportFrameRate.entries.forEach { fps ->
                        FilterChip(
                            selected = prefs.defaultExportFrameRate == fps,
                            onClick = { viewModel.setDefaultExportFrameRate(fps) },
                            label = { Text(fps.displayName) }
                        )
                    }
                }
            }
        }

        item {
            ViralCutCard {
                Text(
                    text = "Storage & Cache Management",
                    style = MaterialTheme.typography.titleMedium,
                    color = ViralCutColors.TextPrimary
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "App Cache: ${TimeAndFormatters.formatBytes(state.storageStatus?.appCacheBytes)} • " +
                        "Free Space: ${TimeAndFormatters.formatBytes(state.storageStatus?.availableBytes)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = ViralCutColors.TextSecondary
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Auto-clean temporary working files",
                        style = MaterialTheme.typography.bodyMedium,
                        color = ViralCutColors.TextPrimary
                    )
                    Switch(
                        checked = prefs.autoDeleteTempCache,
                        onCheckedChange = viewModel::setAutoDeleteCache
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedButton(
                    onClick = { viewModel.clearWorkingCache() },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.Delete, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Clear Working Cache")
                }
            }
        }

        state.statusMessage?.let { msg ->
            item {
                ViralCutCard(borderColor = ViralCutColors.SuccessGreen) {
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodyMedium,
                        color = ViralCutColors.SuccessGreen
                    )
                }
            }
        }
    }
}
