package com.viralcut.ai.core.ai

import com.viralcut.ai.core.common.model.CaptionLanguage
import com.viralcut.ai.core.common.model.ClipCandidate
import com.viralcut.ai.core.common.model.HighlightCategory

enum class AnalysisStrategy {
    SPEECH_BASED,
    SCENE_CHANGE,
    AUDIO_ENERGY_AND_SILENCE,
    KEYWORD_AND_TOPIC,
    STORY_PROGRESSION
}

data class AnalysisConfig(
    val strategies: Set<AnalysisStrategy>,
    val targetCategories: Set<HighlightCategory>,
    val clipDurationSec: Int,
    val requestedCount: Int
)

data class TranscriptSegment(
    val startMs: Long,
    val endMs: Long,
    val text: String,
    val languageCode: String
)

interface HighlightDetectionEngine {
    val engineId: String
    val isAvailableOffline: Boolean
    suspend fun detectHighlights(
        projectId: String,
        sourceUri: String,
        durationMs: Long,
        transcript: List<TranscriptSegment>,
        config: AnalysisConfig
    ): Result<List<ClipCandidate>>
}

interface SpeechTranscriptionEngine {
    val engineId: String
    val isRuntimeIntegrated: Boolean
    suspend fun transcribe(
        audioFilePath: String,
        language: CaptionLanguage
    ): Result<List<TranscriptSegment>>
}

interface ModelRuntime {
    val familyId: String
    val isLoaded: Boolean
    val isRuntimeIntegrated: Boolean
    suspend fun loadModel(modelPath: String): Result<Unit>
    suspend fun unloadModel()
}
