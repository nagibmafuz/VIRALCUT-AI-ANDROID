package com.viralcut.ai.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.viralcut.ai.core.database.entity.AiModelEntity
import com.viralcut.ai.core.database.entity.ClipCandidateEntity
import com.viralcut.ai.core.database.entity.ExportHistoryEntity
import com.viralcut.ai.core.database.entity.ProcessingJobEntity
import com.viralcut.ai.core.database.entity.ProjectEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ProjectDao {
    @Query("SELECT * FROM projects ORDER BY updatedAtMs DESC")
    fun observeAllProjects(): Flow<List<ProjectEntity>>

    @Query("SELECT * FROM projects ORDER BY updatedAtMs DESC LIMIT :limit")
    fun observeRecentProjects(limit: Int): Flow<List<ProjectEntity>>

    @Query("SELECT * FROM projects WHERE id = :id")
    fun observeProjectById(id: String): Flow<ProjectEntity?>

    @Query("SELECT * FROM projects WHERE id = :id")
    suspend fun getProjectById(id: String): ProjectEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProject(project: ProjectEntity)

    @Query("UPDATE projects SET name = :newName, updatedAtMs = :updatedAtMs WHERE id = :id")
    suspend fun renameProject(id: String, newName: String, updatedAtMs: Long)

    @Query("UPDATE projects SET status = :status, updatedAtMs = :updatedAtMs WHERE id = :id")
    suspend fun updateProjectStatus(id: String, status: String, updatedAtMs: Long)

    @Query("DELETE FROM projects WHERE id = :id")
    suspend fun deleteProjectById(id: String)
}

@Dao
interface ClipCandidateDao {
    @Query("SELECT * FROM clip_candidates WHERE projectId = :projectId ORDER BY startMs ASC")
    fun observeClipsForProject(projectId: String): Flow<List<ClipCandidateEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertClips(clips: List<ClipCandidateEntity>)

    @Query("DELETE FROM clip_candidates WHERE projectId = :projectId")
    suspend fun deleteClipsForProject(projectId: String)
}

@Dao
interface ExportHistoryDao {
    @Query("SELECT * FROM export_history ORDER BY exportedAtMs DESC")
    fun observeAllExports(): Flow<List<ExportHistoryEntity>>

    @Query("SELECT * FROM export_history WHERE projectId = :projectId ORDER BY exportedAtMs DESC")
    fun observeExportsForProject(projectId: String): Flow<List<ExportHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExport(export: ExportHistoryEntity)
}

@Dao
interface ProcessingJobDao {
    @Query("SELECT * FROM processing_jobs WHERE isCancelled = 0 ORDER BY updatedAtMs DESC")
    fun observeActiveJobs(): Flow<List<ProcessingJobEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertJob(job: ProcessingJobEntity)

    @Query("DELETE FROM processing_jobs WHERE id = :id")
    suspend fun deleteJob(id: String)
}

@Dao
interface AiModelDao {
    @Query("SELECT * FROM ai_models ORDER BY category ASC, name ASC")
    fun observeAllModels(): Flow<List<AiModelEntity>>

    @Query("SELECT * FROM ai_models WHERE id = :id")
    suspend fun getModelById(id: String): AiModelEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertModels(models: List<AiModelEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertModel(model: AiModelEntity)

    @Query(
        "UPDATE ai_models SET status = :status, progressPercent = :progressPercent, " +
            "downloadedBytes = :downloadedBytes, errorMessage = :errorMessage WHERE id = :id"
    )
    suspend fun updateDownloadState(
        id: String,
        status: String,
        progressPercent: Int,
        downloadedBytes: Long,
        errorMessage: String?
    )

    @Query("SELECT COUNT(*) FROM ai_models")
    suspend fun countModels(): Int
}
