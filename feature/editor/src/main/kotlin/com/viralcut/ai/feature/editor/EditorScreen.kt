package com.viralcut.ai.feature.editor

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.viralcut.ai.core.common.model.CaptionLanguage
import com.viralcut.ai.core.common.model.CaptionPreset
import com.viralcut.ai.core.common.model.LayoutPreset
import com.viralcut.ai.core.common.model.ProcessingEligibility
import com.viralcut.ai.core.common.util.TimeAndFormatters
import com.viralcut.ai.core.designsystem.component.StatusBadge
import com.viralcut.ai.core.designsystem.component.VideoPreviewPlayer
import com.viralcut.ai.core.designsystem.component.ViralCutCard
import com.viralcut.ai.core.designsystem.theme.ViralCutColors

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ProjectWorkspaceRoute(
    onBack: () -> Unit,
    viewModel: EditorViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    val relinkLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            viewModel.relinkLocalVideo(uri.toString())
        }
    }

    Scaffold(
        containerColor = ViralCutColors.DeepNavy,
        topBar = {
            TopAppBar(
                title = { Text(state.project?.name ?: "Project Workspace") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = ViralCutColors.DeepNavy,
                    titleContentColor = ViralCutColors.TextPrimary,
                    navigationIconContentColor = ViralCutColors.TextPrimary
                )
            )
        }
    ) { padding ->
        val project = state.project
        if (project == null) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(16.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Project not found in local database.",
                    color = ViralCutColors.TextSecondary
                )
            }
            return@Scaffold
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                ViralCutCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Source Status",
                            style = MaterialTheme.typography.titleMedium,
                            color = ViralCutColors.TextPrimary
                        )
                        StatusBadge(
                            label = if (state.isSourceAccessible &&
                                project.eligibility == ProcessingEligibility.ELIGIBLE
                            ) {
                                "Media Accessible"
                            } else {
                                "Needs Local Media"
                            },
                            accentColor = if (state.isSourceAccessible &&
                                project.eligibility == ProcessingEligibility.ELIGIBLE
                            ) {
                                ViralCutColors.SuccessGreen
                            } else {
                                ViralCutColors.WarningAmber
                            }
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    if (state.isSourceAccessible &&
                        project.eligibility == ProcessingEligibility.ELIGIBLE &&
                        !project.sourceUri.isNullOrBlank()
                    ) {
                        VideoPreviewPlayer(
                            videoUri = project.sourceUri,
                            fallbackDurationMs = project.durationMs
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                    } else if (project.thumbnailUri != null) {
                        AsyncImage(
                            model = project.thumbnailUri,
                            contentDescription = "Project reference thumbnail (media file not linked)",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(16f / 9f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(ViralCutColors.ElevatedSurface)
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Reference thumbnail only — link an authorized local video to preview playback.",
                            style = MaterialTheme.typography.labelMedium,
                            color = ViralCutColors.WarningAmber
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                    }

                    Text(
                        text = "Duration: ${TimeAndFormatters.formatDurationMs(project.durationMs)} • " +
                            "Resolution: ${TimeAndFormatters.formatResolution(project.width, project.height)} • " +
                            "FPS: ${TimeAndFormatters.formatFrameRate(project.frameRate)}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = ViralCutColors.TextSecondary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = project.eligibilityMessage,
                        style = MaterialTheme.typography.bodyMedium,
                        color = ViralCutColors.TextSecondary
                    )

                    if (!state.isSourceAccessible) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Button(
                            onClick = {
                                relinkLauncher.launch(
                                    arrayOf(
                                        "video/mp4",
                                        "video/quicktime",
                                        "video/x-matroska",
                                        "video/*"
                                    )
                                )
                            },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ViralCutColors.ElectricViolet
                            )
                        ) {
                            Icon(Icons.Rounded.UploadFile, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Link / Re-link Local Video")
                        }
                    }
                }
            }

            item {
                ViralCutCard {
                    Text(
                        text = "Layout Preset",
                        style = MaterialTheme.typography.titleMedium,
                        color = ViralCutColors.TextPrimary
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        LayoutPreset.entries.forEach { preset ->
                            FilterChip(
                                selected = project.layoutPreset == preset,
                                onClick = {
                                    viewModel.updateSettings(
                                        layoutPreset = preset,
                                        captionPreset = project.captionPreset,
                                        captionLanguage = project.captionLanguage
                                    )
                                },
                                label = { Text(preset.displayName) }
                            )
                        }
                    }
                }
            }

            item {
                ViralCutCard {
                    Text(
                        text = "Caption Preset & Language",
                        style = MaterialTheme.typography.titleMedium,
                        color = ViralCutColors.TextPrimary
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CaptionPreset.entries.forEach { preset ->
                            FilterChip(
                                selected = project.captionPreset == preset,
                                onClick = {
                                    viewModel.updateSettings(
                                        layoutPreset = project.layoutPreset,
                                        captionPreset = preset,
                                        captionLanguage = project.captionLanguage
                                    )
                                },
                                label = { Text(preset.displayName) }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Language / Locale",
                        style = MaterialTheme.typography.labelMedium,
                        color = ViralCutColors.TextSecondary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CaptionLanguage.entries.forEach { lang ->
                            FilterChip(
                                selected = project.captionLanguage == lang,
                                onClick = {
                                    viewModel.updateSettings(
                                        layoutPreset = project.layoutPreset,
                                        captionPreset = project.captionPreset,
                                        captionLanguage = lang
                                    )
                                },
                                label = { Text(lang.displayName) }
                            )
                        }
                    }
                }
            }

            item {
                ViralCutCard(borderColor = ViralCutColors.CyanAccent.copy(alpha = 0.5f)) {
                    Row(verticalAlignment = Alignment.Top) {
                        Icon(
                            Icons.Rounded.Info,
                            contentDescription = null,
                            tint = ViralCutColors.CyanAccent
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "Phase 1 Foundation Active",
                                style = MaterialTheme.typography.titleMedium,
                                color = ViralCutColors.TextPrimary
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Project metadata, source verification, layout presets, and caption settings are saved in Room. " +
                                    "Media3 Transformer MP4 rendering (Phase 2) and on-device Whisper/LLM analysis (Phase 3) are staged next and never faked.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = ViralCutColors.TextSecondary
                            )
                        }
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
}
