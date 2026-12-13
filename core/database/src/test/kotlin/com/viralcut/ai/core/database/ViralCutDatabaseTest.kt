package com.viralcut.ai.core.database

import com.viralcut.ai.core.common.model.MediaSourceType
import com.viralcut.ai.core.common.model.ProcessingEligibility
import com.viralcut.ai.core.common.model.ProjectStatus
import com.viralcut.ai.core.common.model.VideoMetadata
import com.viralcut.ai.core.database.dao.ClipCandidateDao
import com.viralcut.ai.core.database.dao.ExportHistoryDao
import com.viralcut.ai.core.database.dao.ProcessingJobDao
import com.viralcut.ai.core.database.dao.ProjectDao
import com.viralcut.ai.core.database.entity.ClipCandidateEntity
import com.viralcut.ai.core.database.entity.ExportHistoryEntity
import com.viralcut.ai.core.database.entity.ProcessingJobEntity
import com.viralcut.ai.core.database.entity.ProjectEntity
import com.viralcut.ai.core.database.repository.ProjectRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

class ViralCutDatabaseTest {
    private lateinit var repository: ProjectRepository
    private val projects = mutableMapOf<String, ProjectEntity>()
    private val projectFlow = MutableStateFlow<List<ProjectEntity>>(emptyList())

    @Before
    fun setup() {
        projects.clear()
        projectFlow.value = emptyList()
        val projectDao = object : ProjectDao {
            override fun observeAllProjects(): Flow<List<ProjectEntity>> = projectFlow
            override fun observeRecentProjects(limit: Int): Flow<List<ProjectEntity>> =
                projectFlow
            override fun observeProjectById(id: String) =
                MutableStateFlow(projects[id])
            override suspend fun getProjectById(id: String): ProjectEntity? = projects[id]
            override suspend fun upsertProject(project: ProjectEntity) {
                projects[project.id] = project
                projectFlow.value = projects.values.sortedByDescending { it.updatedAtMs }
            }
            override suspend fun renameProject(id: String, newName: String, updatedAtMs: Long) {
                projects[id]?.let { projects[id] = it.copy(name = newName, updatedAtMs = updatedAtMs) }
                projectFlow.value = projects.values.sortedByDescending { it.updatedAtMs }
            }
            override suspend fun updateProjectStatus(id: String, status: String, updatedAtMs: Long) {
                projects[id]?.let { projects[id] = it.copy(status = status, updatedAtMs = updatedAtMs) }
                projectFlow.value = projects.values.sortedByDescending { it.updatedAtMs }
            }
            override suspend fun deleteProjectById(id: String) {
                projects.remove(id)
                projectFlow.value = projects.values.sortedByDescending { it.updatedAtMs }
            }
        }
        repository = ProjectRepository(
            projectDao = projectDao,
            clipCandidateDao = object : ClipCandidateDao {
                override fun observeClipsForProject(projectId: String) = MutableStateFlow(emptyList<ClipCandidateEntity>())
                override suspend fun upsertClips(clips: List<ClipCandidateEntity>) = Unit
                override suspend fun deleteClipsForProject(projectId: String) = Unit
            },
            exportHistoryDao = object : ExportHistoryDao {
                override fun observeAllExports() = MutableStateFlow(emptyList<ExportHistoryEntity>())
                override fun observeExportsForProject(projectId: String) = MutableStateFlow(emptyList<ExportHistoryEntity>())
                override suspend fun insertExport(export: ExportHistoryEntity) = Unit
            },
            processingJobDao = object : ProcessingJobDao {
                override fun observeActiveJobs() = MutableStateFlow(emptyList<ProcessingJobEntity>())
                override suspend fun upsertJob(job: ProcessingJobEntity) = Unit
                override suspend fun deleteJob(id: String) = Unit
            },
            ioDispatcher = Dispatchers.Unconfined
        )
    }

    @Test
    fun `create rename duplicate and delete project persists properly`() = runTest {
        val created = repository.createProjectFromMetadata(
            VideoMetadata(
                title = "Gameplay Highlight Raw",
                sourceUri = "content://media/external/video/media/42",
                sourceType = MediaSourceType.LOCAL_FILE,
                durationMs = 95_000L,
                width = 1920,
                height = 1080,
                frameRate = 60f,
                fileSizeBytes = 120_000_000L,
                mimeType = "video/mp4",
                thumbnailUri = null,
                eligibility = ProcessingEligibility.ELIGIBLE,
                eligibilityReason = "Ready"
            )
        )

        repository.renameProject(created.id, "Renamed Highlight")
        val fetched = repository.observeProject(created.id).first()
        assertNotNull(fetched)
        assertEquals("Renamed Highlight", fetched!!.name)

        val duplicate = repository.duplicateProject(created.id)
        assertNotNull(duplicate)
        assertEquals("Renamed Highlight (Copy)", duplicate!!.name)
        assertEquals(2, repository.observeAllProjects().first().size)

        repository.deleteProject(created.id)
        assertNull(repository.observeProject(created.id).first())
        assertEquals(1, repository.observeAllProjects().first().size)
    }

    @Test
    fun `persists youtube project and links imported local video to it`() = runTest {
        val ytProject = repository.createProjectFromMetadata(
            metadata = VideoMetadata(
                title = "Creator Podcast Episode 12",
                sourceUri = null,
                sourceType = MediaSourceType.YOUTUBE_URL,
                durationMs = null,
                width = null,
                height = null,
                frameRate = null,
                fileSizeBytes = null,
                mimeType = null,
                thumbnailUri = "https://i.ytimg.com/vi/dQw4w9WgXcQ/hqdefault.jpg",
                authorName = "CreatorChannel",
                eligibility = ProcessingEligibility.METADATA_ONLY_NO_DIRECT_MEDIA,
                eligibilityReason = "Video information loaded — media file required"
            ),
            youtubeUrl = "https://youtu.be/dQw4w9WgXcQ?si=share",
            youtubeVideoId = "dQw4w9WgXcQ"
        )

        assertEquals(ProjectStatus.DRAFT, ytProject.status)
        assertEquals("dQw4w9WgXcQ", ytProject.youtubeVideoId)
        assertEquals("https://youtu.be/dQw4w9WgXcQ?si=share", ytProject.youtubeUrl)
        assertNull(ytProject.sourceUri)

        val linked = repository.attachLocalMediaToProject(
            projectId = ytProject.id,
            metadata = VideoMetadata(
                title = "episode_12_master.mp4",
                sourceUri = "content://media/external/video/media/99",
                sourceType = MediaSourceType.LOCAL_FILE,
                durationMs = 180_000L,
                width = 1920,
                height = 1080,
                frameRate = 60f,
                fileSizeBytes = 250_000_000L,
                mimeType = "video/mp4",
                thumbnailUri = "file:///cache/thumb.jpg",
                eligibility = ProcessingEligibility.ELIGIBLE,
                eligibilityReason = "Local video verified via direct URI access."
            )
        )

        assertNotNull(linked)
        assertEquals(ytProject.id, linked!!.id)
        assertEquals("dQw4w9WgXcQ", linked.youtubeVideoId)
        assertEquals("https://youtu.be/dQw4w9WgXcQ?si=share", linked.youtubeUrl)
        assertEquals("content://media/external/video/media/99", linked.sourceUri)
        assertEquals(ProjectStatus.READY_FOR_EDIT, linked.status)
        assertEquals(ProcessingEligibility.ELIGIBLE, linked.eligibility)
    }
}
