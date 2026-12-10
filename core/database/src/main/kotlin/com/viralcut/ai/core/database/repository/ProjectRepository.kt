package com.viralcut.ai.core.database.repository

import com.viralcut.ai.core.common.di.IoDispatcher
import com.viralcut.ai.core.common.model.CaptionLanguage
import com.viralcut.ai.core.common.model.CaptionPreset
import com.viralcut.ai.core.common.model.ClipCandidate
import com.viralcut.ai.core.common.model.ExportRecord
import com.viralcut.ai.core.common.model.LayoutPreset
import com.viralcut.ai.core.common.model.MediaSourceType
import com.viralcut.ai.core.common.model.ProcessingEligibility
import com.viralcut.ai.core.common.model.ProcessingJobInfo
import com.viralcut.ai.core.common.model.ProjectStatus
import com.viralcut.ai.core.common.model.VideoMetadata
import com.viralcut.ai.core.common.model.VideoProject
import com.viralcut.ai.core.database.dao.ClipCandidateDao
import com.viralcut.ai.core.database.dao.ExportHistoryDao
import com.viralcut.ai.core.database.dao.ProcessingJobDao
import com.viralcut.ai.core.database.dao.ProjectDao
import com.viralcut.ai.core.database.entity.toDomain
import com.viralcut.ai.core.database.entity.toEntity
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ProjectRepository @Inject constructor(
    private val projectDao: ProjectDao,
    private val clipCandidateDao: ClipCandidateDao,
    private val exportHistoryDao: ExportHistoryDao,
    private val processingJobDao: ProcessingJobDao,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher
) {
    fun observeAllProjects(): Flow<List<VideoProject>> =
        projectDao.observeAllProjects().map { list -> list.map { it.toDomain() } }

    fun observeRecentProjects(limit: Int = 5): Flow<List<VideoProject>> =
        projectDao.observeRecentProjects(limit).map { list -> list.map { it.toDomain() } }

    fun observeProject(projectId: String): Flow<VideoProject?> =
        projectDao.observeProjectById(projectId).map { it?.toDomain() }

    fun observeClipsForProject(projectId: String): Flow<List<ClipCandidate>> =
        clipCandidateDao.observeClipsForProject(projectId).map { list -> list.map { it.toDomain() } }

    fun observeAllExports(): Flow<List<ExportRecord>> =
        exportHistoryDao.observeAllExports().map { list -> list.map { it.toDomain() } }

    fun observeActiveJobs(): Flow<List<ProcessingJobInfo>> =
        processingJobDao.observeActiveJobs().map { list -> list.map { it.toDomain() } }

    suspend fun createProjectFromMetadata(
        metadata: VideoMetadata,
        youtubeUrl: String? = null,
        youtubeVideoId: String? = null,
        defaultCaptionLanguage: CaptionLanguage = CaptionLanguage.ENGLISH
    ): VideoProject = withContext(ioDispatcher) {
        val now = System.currentTimeMillis()
        val status = when (metadata.eligibility) {
            ProcessingEligibility.ELIGIBLE -> ProjectStatus.READY_FOR_EDIT
            ProcessingEligibility.METADATA_ONLY_NO_DIRECT_MEDIA -> ProjectStatus.DRAFT
            ProcessingEligibility.SOURCE_UNAVAILABLE -> ProjectStatus.SOURCE_MISSING
            else -> ProjectStatus.DRAFT
        }
        val project = VideoProject(
            id = UUID.randomUUID().toString(),
            name = metadata.title.ifBlank { "Untitled Project" },
            sourceType = metadata.sourceType,
            sourceUri = metadata.sourceUri,
            youtubeUrl = youtubeUrl,
            youtubeVideoId = youtubeVideoId,
            thumbnailUri = metadata.thumbnailUri,
            durationMs = metadata.durationMs,
            width = metadata.width,
            height = metadata.height,
            frameRate = metadata.frameRate,
            fileSizeBytes = metadata.fileSizeBytes,
            status = status,
            eligibility = metadata.eligibility,
            eligibilityMessage = metadata.eligibilityReason,
            layoutPreset = LayoutPreset.VERTICAL_FULL_SCREEN,
            captionPreset = CaptionPreset.MODERN_CREATOR,
            captionLanguage = defaultCaptionLanguage,
            createdAtMs = now,
            updatedAtMs = now
        )
        projectDao.upsertProject(project.toEntity())
        project
    }

    suspend fun attachLocalMediaToProject(
        projectId: String,
        metadata: VideoMetadata
    ): VideoProject? = withContext(ioDispatcher) {
        val existing = projectDao.getProjectById(projectId)?.toDomain() ?: return@withContext null
        val now = System.currentTimeMillis()
        val updated = existing.copy(
            sourceType = MediaSourceType.LOCAL_FILE,
            sourceUri = metadata.sourceUri,
            thumbnailUri = metadata.thumbnailUri ?: existing.thumbnailUri,
            durationMs = metadata.durationMs ?: existing.durationMs,
            width = metadata.width ?: existing.width,
            height = metadata.height ?: existing.height,
            frameRate = metadata.frameRate ?: existing.frameRate,
            fileSizeBytes = metadata.fileSizeBytes ?: existing.fileSizeBytes,
            eligibility = metadata.eligibility,
            eligibilityMessage = metadata.eligibilityReason,
            status = if (metadata.eligibility == ProcessingEligibility.ELIGIBLE) {
                ProjectStatus.READY_FOR_EDIT
            } else {
                ProjectStatus.DRAFT
            },
            updatedAtMs = now
        )
        projectDao.upsertProject(updated.toEntity())
        updated
    }

    suspend fun renameProject(projectId: String, newName: String) = withContext(ioDispatcher) {
        val clean = newName.trim()
        if (clean.isNotEmpty()) {
            projectDao.renameProject(projectId, clean, System.currentTimeMillis())
        }
    }

    suspend fun duplicateProject(projectId: String): VideoProject? = withContext(ioDispatcher) {
        val existing = projectDao.getProjectById(projectId)?.toDomain() ?: return@withContext null
        val now = System.currentTimeMillis()
        val copy = existing.copy(
            id = UUID.randomUUID().toString(),
            name = "${existing.name} (Copy)",
            createdAtMs = now,
            updatedAtMs = now
        )
        projectDao.upsertProject(copy.toEntity())
        copy
    }

    suspend fun deleteProject(projectId: String) = withContext(ioDispatcher) {
        projectDao.deleteProjectById(projectId)
    }

    suspend fun markSourceMissing(projectId: String) = withContext(ioDispatcher) {
        val existing = projectDao.getProjectById(projectId)?.toDomain() ?: return@withContext
        val updated = existing.copy(
            status = ProjectStatus.SOURCE_MISSING,
            eligibility = ProcessingEligibility.SOURCE_UNAVAILABLE,
            eligibilityMessage = "Source media file is missing or URI permission expired. Re-link a local file.",
            updatedAtMs = System.currentTimeMillis()
        )
        projectDao.upsertProject(updated.toEntity())
    }

    suspend fun updateEditorSettings(
        projectId: String,
        layoutPreset: LayoutPreset,
        captionPreset: CaptionPreset,
        captionLanguage: CaptionLanguage
    ) = withContext(ioDispatcher) {
        val existing = projectDao.getProjectById(projectId)?.toDomain() ?: return@withContext
        val updated = existing.copy(
            layoutPreset = layoutPreset,
            captionPreset = captionPreset,
            captionLanguage = captionLanguage,
            updatedAtMs = System.currentTimeMillis()
        )
        projectDao.upsertProject(updated.toEntity())
    }
}
