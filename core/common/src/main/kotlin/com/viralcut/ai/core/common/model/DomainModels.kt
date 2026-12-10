package com.viralcut.ai.core.common.model

enum class MediaSourceType {
    LOCAL_FILE,
    YOUTUBE_URL,
    AUTHORIZED_URL
}

enum class ProcessingEligibility {
    ELIGIBLE,
    METADATA_ONLY_NO_DIRECT_MEDIA,
    INVALID_SOURCE,
    MISSING_PERMISSION,
    SOURCE_UNAVAILABLE
}

enum class ProjectStatus {
    DRAFT,
    READY_FOR_ANALYSIS,
    QUEUED,
    ANALYZING,
    READY_FOR_EDIT,
    EXPORTING,
    EXPORTED,
    SOURCE_MISSING,
    FAILED
}

enum class ProcessingMode {
    LOCAL_AI,
    CLOUD_AI
}

enum class HighlightCategory(val displayName: String) {
    VIRAL_MOMENTS("Viral Moments"),
    FUNNY_MOMENTS("Funny Moments"),
    EMOTIONAL_MOMENTS("Emotional Moments"),
    GAMING_HIGHLIGHTS("Gaming Highlights"),
    SURPRISING_MOMENTS("Surprising Moments"),
    STORYTELLING("Storytelling"),
    EDUCATIONAL_MOMENTS("Educational Moments"),
    ACTION_MOMENTS("Action Moments")
}

enum class LayoutPreset(val displayName: String) {
    VERTICAL_FULL_SCREEN("Vertical Full Screen (9:16)"),
    STREAMER_TOP_GAMEPLAY_BOTTOM("Streamer Top + Gameplay Bottom"),
    GAMEPLAY_FULL_SCREEN("Gameplay Full Screen"),
    FACECAM_OVERLAY("Facecam Overlay"),
    SPLIT_SCREEN("Split Screen"),
    ORIGINAL_ASPECT_RATIO("Original Aspect Ratio")
}

enum class CaptionPreset(val displayName: String) {
    MODERN_CREATOR("Modern Creator"),
    BOLD_VIRAL("Bold Viral"),
    MINIMAL_WHITE("Minimal White"),
    GAMING_NEON("Gaming Neon"),
    KARAOKE("Karaoke"),
    DOCUMENTARY("Documentary"),
    CLASSIC_SUBTITLE("Classic Subtitle")
}

enum class CaptionLanguage(
    val code: String,
    val displayName: String
) {
    ENGLISH("en", "English"),
    CANADIAN_ENGLISH("en-CA", "English (Canada)"),
    FRENCH("fr", "French"),
    CANADIAN_FRENCH("fr-CA", "French (Canada)"),
    BENGALI("bn", "Bengali"),
    SPANISH("es", "Spanish"),
    RUSSIAN("ru", "Russian"),
    GERMAN("de", "German"),
    PORTUGUESE("pt", "Portuguese"),
    HINDI("hi", "Hindi"),
    ARABIC("ar", "Arabic")
}

enum class ExportResolution(val displayName: String, val heightPx: Int?) {
    RES_720P("720p", 720),
    RES_1080P("1080p", 1080),
    SOURCE("Source Resolution", null)
}

enum class ExportFrameRate(val displayName: String, val fps: Int?) {
    SOURCE_FPS("Source FPS", null),
    FPS_30("30 FPS", 30),
    FPS_60("60 FPS (if supported)", 60)
}

data class VideoMetadata(
    val title: String,
    val sourceUri: String?,
    val sourceType: MediaSourceType,
    val durationMs: Long?,
    val width: Int?,
    val height: Int?,
    val frameRate: Float?,
    val fileSizeBytes: Long?,
    val mimeType: String?,
    val thumbnailUri: String?,
    val authorName: String? = null,
    val eligibility: ProcessingEligibility,
    val eligibilityReason: String
)

data class VideoProject(
    val id: String,
    val name: String,
    val sourceType: MediaSourceType,
    val sourceUri: String?,
    val youtubeUrl: String?,
    val youtubeVideoId: String?,
    val thumbnailUri: String?,
    val durationMs: Long?,
    val width: Int?,
    val height: Int?,
    val frameRate: Float?,
    val fileSizeBytes: Long?,
    val status: ProjectStatus,
    val eligibility: ProcessingEligibility,
    val eligibilityMessage: String,
    val layoutPreset: LayoutPreset,
    val captionPreset: CaptionPreset,
    val captionLanguage: CaptionLanguage,
    val createdAtMs: Long,
    val updatedAtMs: Long
)

data class ClipCandidate(
    val id: String,
    val projectId: String,
    val startMs: Long,
    val endMs: Long,
    val highlightScore: Float,
    val category: HighlightCategory,
    val explanation: String,
    val hookTitle: String,
    val isSelected: Boolean = true
) {
    val durationMs: Long get() = (endMs - startMs).coerceAtLeast(0L)
}

data class ExportRecord(
    val id: String,
    val projectId: String,
    val fileName: String,
    val outputUri: String,
    val resolutionLabel: String,
    val durationMs: Long,
    val fileSizeBytes: Long,
    val exportedAtMs: Long,
    val validated: Boolean
)

data class ProcessingJobInfo(
    val id: String,
    val projectId: String,
    val stage: String,
    val progressPercent: Int,
    val isCancelled: Boolean,
    val errorMessage: String?,
    val updatedAtMs: Long
)

data class StorageStatus(
    val availableBytes: Long,
    val totalBytes: Long,
    val appCacheBytes: Long,
    val modelsBytes: Long
)

data class UserPreferences(
    val processingMode: ProcessingMode = ProcessingMode.LOCAL_AI,
    val cloudUploadConsentGranted: Boolean = false,
    val defaultClipDurationSec: Int = 30,
    val defaultExportResolution: ExportResolution = ExportResolution.RES_1080P,
    val defaultExportFrameRate: ExportFrameRate = ExportFrameRate.SOURCE_FPS,
    val defaultCaptionLanguage: CaptionLanguage = CaptionLanguage.ENGLISH,
    val autoDeleteTempCache: Boolean = true
)
