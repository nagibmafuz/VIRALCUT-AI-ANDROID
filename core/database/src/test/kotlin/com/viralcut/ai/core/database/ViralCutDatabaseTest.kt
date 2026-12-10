package com.viralcut.ai.core.database

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.viralcut.ai.core.common.model.MediaSourceType
import com.viralcut.ai.core.common.model.ProcessingEligibility
import com.viralcut.ai.core.common.model.VideoMetadata
import com.viralcut.ai.core.database.repository.ProjectRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ViralCutDatabaseTest {

    private lateinit var database: ViralCutDatabase
    private lateinit var repository: ProjectRepository

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, ViralCutDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = ProjectRepository(
            projectDao = database.projectDao(),
            clipCandidateDao = database.clipCandidateDao(),
            exportHistoryDao = database.exportHistoryDao(),
            processingJobDao = database.processingJobDao(),
            ioDispatcher = Dispatchers.Unconfined
        )
    }

    @After
    fun teardown() {
        database.close()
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
}
