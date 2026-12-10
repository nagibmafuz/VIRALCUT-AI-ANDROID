package com.viralcut.ai.feature.captions

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.viralcut.ai.core.common.model.CaptionLanguage
import com.viralcut.ai.core.common.model.CaptionPreset
import com.viralcut.ai.core.designsystem.component.SectionHeader
import com.viralcut.ai.core.designsystem.component.ViralCutCard
import com.viralcut.ai.core.designsystem.theme.ViralCutColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CaptionStudioRoute(
    viewModel: CaptionStudioViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            SectionHeader(
                title = "Caption Studio",
                subtitle = "Configure caption presets, language/locale defaults & live text preview"
            )
        }

        item {
            val previewColors = when (state.selectedPreset) {
                CaptionPreset.GAMING_NEON -> Color(0xFF07131A) to ViralCutColors.CyanAccent
                CaptionPreset.BOLD_VIRAL -> Color(0xFF1A1025) to Color(0xFFFACC15)
                CaptionPreset.MINIMAL_WHITE -> Color(0xFF111827) to Color.White
                CaptionPreset.KARAOKE -> Color(0xFF1E1B4B) to ViralCutColors.SoftLilac
                CaptionPreset.DOCUMENTARY -> Color(0xFF0F172A) to Color(0xFFE2E8F0)
                CaptionPreset.CLASSIC_SUBTITLE -> Color.Black to Color.White
                CaptionPreset.MODERN_CREATOR -> Color(0xFF14182B) to Color.White
            }

            ViralCutCard {
                Text(
                    text = "Live Caption Preview (${state.selectedPreset.displayName})",
                    style = MaterialTheme.typography.titleMedium,
                    color = ViralCutColors.TextPrimary
                )
                Spacer(modifier = Modifier.height(10.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(previewColors.first)
                        .padding(16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    val wrapped = wrapByCharLimit(state.sampleTranscript, state.maxCharsPerLine)
                    Text(
                        text = wrapped,
                        color = previewColors.second,
                        fontSize = state.fontSizeSp.sp,
                        fontWeight = if (state.selectedPreset == CaptionPreset.BOLD_VIRAL ||
                            state.selectedPreset == CaptionPreset.GAMING_NEON
                        ) {
                            FontWeight.ExtraBold
                        } else {
                            FontWeight.SemiBold
                        },
                        textAlign = TextAlign.Center,
                        lineHeight = (state.fontSizeSp * 1.25f).sp
                    )
                }
            }
        }

        item {
            ViralCutCard {
                Text(
                    text = "Caption Presets",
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
                            selected = state.selectedPreset == preset,
                            onClick = { viewModel.selectPreset(preset) },
                            label = { Text(preset.displayName) }
                        )
                    }
                }
            }
        }

        item {
            ViralCutCard {
                Text(
                    text = "Transcription Language & Locale",
                    style = MaterialTheme.typography.titleMedium,
                    color = ViralCutColors.TextPrimary
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Includes English (Canada) and French (Canada) locale variants; saved in Settings.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = ViralCutColors.TextSecondary
                )
                Spacer(modifier = Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CaptionLanguage.entries.forEach { lang ->
                        FilterChip(
                            selected = state.selectedLanguage == lang,
                            onClick = { viewModel.selectLanguage(lang) },
                            label = { Text(lang.displayName) }
                        )
                    }
                }
            }
        }

        item {
            ViralCutCard {
                Text(
                    text = "Typography & Correction Preview",
                    style = MaterialTheme.typography.titleMedium,
                    color = ViralCutColors.TextPrimary
                )
                Spacer(modifier = Modifier.height(10.dp))

                OutlinedTextField(
                    value = state.sampleTranscript,
                    onValueChange = viewModel::updateSampleText,
                    label = { Text("Preview / Manual Transcript Line") },
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "Font Size: ${state.fontSizeSp.toInt()} sp",
                    style = MaterialTheme.typography.bodyMedium,
                    color = ViralCutColors.TextSecondary
                )
                Slider(
                    value = state.fontSizeSp,
                    onValueChange = viewModel::updateFontSize,
                    valueRange = 14f..32f
                )

                Text(
                    text = "Max Characters Per Line: ${state.maxCharsPerLine}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = ViralCutColors.TextSecondary
                )
                Slider(
                    value = state.maxCharsPerLine.toFloat(),
                    onValueChange = { viewModel.updateMaxChars(it.toInt()) },
                    valueRange = 16f..42f
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Word-by-word highlight",
                        style = MaterialTheme.typography.bodyLarge,
                        color = ViralCutColors.TextPrimary
                    )
                    Switch(
                        checked = state.wordHighlightEnabled,
                        onCheckedChange = viewModel::setWordHighlight
                    )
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
                    Text(
                        text = "Offline Whisper speech-to-text transcription is scheduled for Phase 3 via whisper.cpp integration. " +
                            "Preset and language selections here are real and persisted for upcoming transcription & export.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = ViralCutColors.TextSecondary
                    )
                }
            }
        }
    }
}

private fun wrapByCharLimit(input: String, maxChars: Int): String {
    val words = input.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
    if (words.isEmpty()) return ""
    val lines = mutableListOf<String>()
    var current = StringBuilder()
    for (word in words) {
        if (current.isEmpty()) {
            current.append(word)
        } else if (current.length + 1 + word.length <= maxChars) {
            current.append(' ').append(word)
        } else {
            lines.add(current.toString())
            current = StringBuilder(word)
        }
    }
    if (current.isNotEmpty()) lines.add(current.toString())
    return lines.take(2).joinToString("\n")
}
