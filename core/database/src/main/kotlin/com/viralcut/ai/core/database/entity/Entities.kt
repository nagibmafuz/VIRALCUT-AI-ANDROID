package com.viralcut.ai.core.database.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.viralcut.ai.core.common.model.CaptionLanguage
import com.viralcut.ai.core.common.model.CaptionPreset
import com.viralcut.ai.core.common.model.ClipCandidate
import com.viralcut.ai.core.common.model.ExportRecord
import com.viralcut.ai.core.common.model.HighlightCategory
import com.viralcut.ai.core.common.model.LayoutPreset
import com.viralcut.ai.core.common.model.MediaSourceType
import com.viralcut.ai.core.common.model.ProcessingEligibility
import com.viralcut.ai.core.common.model.ProcessingJobInfo
import com.viralcut.ai.core.common.model.ProjectStatus
import com.viralcut.ai.core.common.model.VideoProject

@Entity(tableName = "projects")
data class ProjectEntity(
    @PrimaryKey val id: String,
    val name: String,
    val sourceType: String,
    val sourceUri: String?,
    val youtubeUrl: String?,
    val youtubeVideoId: String?,
    val thumbnailUri: String?,
    val durationMs: Long?,
    val width: Int?,
    val height: Int?,
    val frameRate: Float?,
    val fileSizeBytes: Long?,
    val status: String,
    val eligibility: String,
    val eligibilityMessage: String,
    val layoutPreset: String,
    val captionPreset: String,
    val captionLanguage: String,
    val createdAtMs: Long,
    val updatedAtMs: Long
)

@Entity(
    tableName = "clip_candidates",
    foreignKeys = [
        ForeignKey(
            entity = ProjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["projectId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["projectId"])]
)
data class ClipCandidateEntity(
    @PrimaryKey val id: String,
    val projectId: String,
    val startMs: Long,
    val endMs: Long,
    val highlightScore: Float,
    val category: String,
    val explanation: String,
    val hookTitle: String,
    val isSelected: Boolean
)

@Entity(
    tableName = "export_history",
    foreignKeys = [
        ForeignKey(
            entity = ProjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["projectId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["projectId"])]
)
data class ExportHistoryEntity(
    @PrimaryKey val id: String,
    val projectId: String,
    val fileName: String,
    val outputUri: String,
    val resolutionLabel: String,
    val durationMs: Long,
    val fileSizeBytes: Long,
    val exportedAtMs: Long,
    val validated: Boolean
)

@Entity(
    tableName = "processing_jobs",
    foreignKeys = [
        ForeignKey(
            entity = ProjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["projectId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["projectId"])]
)
data class ProcessingJobEntity(
    @PrimaryKey val id: String,
    val projectId: String,
    val stage: String,
    val progressPercent: Int,
    val isCancelled: Boolean,
    val errorMessage: String?,
    val updatedAtMs: Long
)

@Entity(tableName = "ai_models")
data class AiModelEntity(
    @PrimaryKey val id: String,
    val name: String,
    val category: String,
    val purpose: String,
    val downloadSizeBytes: Long,
    val installedSizeBytes: Long?,
    val requiredRamMb: Int,
    val languageSupport: String,
    val license: String,
    val officialRepoUrl: String,
    val downloadUrl: String?,
    val modelFormat: String,
    val downloadedBytes: Long,
    val localFilePath: String?,
    val checksumSha256: String?,
    val status: String,
    val progressPercent: Int,
    val errorMessage: String?
)

fun ProjectEntity.toDomain(): VideoProject = VideoProject(
    id = id,
    name = name,
    sourceType = enumValueOrDefault(sourceType, MediaSourceType.LOCAL_FILE),
    sourceUri = sourceUri,
    youtubeUrl = youtubeUrl,
    youtubeVideoId = youtubeVideoId,
    thumbnailUri = thumbnailUri,
    durationMs = durationMs,
    width = width,
    height = height,
    frameRate = frameRate,
    fileSizeBytes = fileSizeBytes,
    status = enumValueOrDefault(status, ProjectStatus.DRAFT),
    eligibility = enumValueOrDefault(eligibility, ProcessingEligibility.INVALID_SOURCE),
    eligibilityMessage = eligibilityMessage,
    layoutPreset = enumValueOrDefault(layoutPreset, LayoutPreset.VERTICAL_FULL_SCREEN),
    captionPreset = enumValueOrDefault(captionPreset, CaptionPreset.MODERN_CREATOR),
    captionLanguage = CaptionLanguage.entries.firstOrNull { it.code == captionLanguage }
        ?: CaptionLanguage.ENGLISH,
    createdAtMs = createdAtMs,
    updatedAtMs = updatedAtMs
)

fun VideoProject.toEntity(): ProjectEntity = ProjectEntity(
    id = id,
    name = name,
    sourceType = sourceType.name,
    sourceUri = sourceUri,
    youtubeUrl = youtubeUrl,
    youtubeVideoId = youtubeVideoId,
    thumbnailUri = thumbnailUri,
    durationMs = durationMs,
    width = width,
    height = height,
    frameRate = frameRate,
    fileSizeBytes = fileSizeBytes,
    status = status.name,
    eligibility = eligibility.name,
    eligibilityMessage = eligibilityMessage,
    layoutPreset = layoutPreset.name,
    captionPreset = captionPreset.name,
    captionLanguage = captionLanguage.code,
    createdAtMs = createdAtMs,
    updatedAtMs = updatedAtMs
)

fun ClipCandidateEntity.toDomain(): ClipCandidate = ClipCandidate(
    id = id,
    projectId = projectId,
    startMs = startMs,
    endMs = endMs,
    highlightScore = highlightScore,
    category = enumValueOrDefault(category, HighlightCategory.VIRAL_MOMENTS),
    explanation = explanation,
    hookTitle = hookTitle,
    isSelected = isSelected
)

fun ClipCandidate.toEntity(): ClipCandidateEntity = ClipCandidateEntity(
    id = id,
    projectId = projectId,
    startMs = startMs,
    endMs = endMs,
    highlightScore = highlightScore,
    category = category.name,
    explanation = explanation,
    hookTitle = hookTitle,
    isSelected = isSelected
)

fun ExportHistoryEntity.toDomain(): ExportRecord = ExportRecord(
    id = id,
    projectId = projectId,
    fileName = fileName,
    outputUri = outputUri,
    resolutionLabel = resolutionLabel,
    durationMs = durationMs,
    fileSizeBytes = fileSizeBytes,
    exportedAtMs = exportedAtMs,
    validated = validated
)

fun ProcessingJobEntity.toDomain(): ProcessingJobInfo = ProcessingJobInfo(
    id = id,
    projectId = projectId,
    stage = stage,
    progressPercent = progressPercent,
    isCancelled = isCancelled,
    errorMessage = errorMessage,
    updatedAtMs = updatedAtMs
)

private inline fun <reified T : Enum<T>> enumValueOrDefault(name: String, default: T): T =
    runCatching { enumValueOf<T>(name) }.getOrDefault(default)
