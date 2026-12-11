package com.viralcut.ai.core.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.viralcut.ai.core.database.dao.AiModelDao
import com.viralcut.ai.core.database.dao.ClipCandidateDao
import com.viralcut.ai.core.database.dao.ExportHistoryDao
import com.viralcut.ai.core.database.dao.ProcessingJobDao
import com.viralcut.ai.core.database.dao.ProjectDao
import com.viralcut.ai.core.database.entity.AiModelEntity
import com.viralcut.ai.core.database.entity.ClipCandidateEntity
import com.viralcut.ai.core.database.entity.ExportHistoryEntity
import com.viralcut.ai.core.database.entity.ProcessingJobEntity
import com.viralcut.ai.core.database.entity.ProjectEntity
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Database(
    entities = [
        ProjectEntity::class,
        ClipCandidateEntity::class,
        ExportHistoryEntity::class,
        ProcessingJobEntity::class,
        AiModelEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class ViralCutDatabase : RoomDatabase() {
    abstract fun projectDao(): ProjectDao
    abstract fun clipCandidateDao(): ClipCandidateDao
    abstract fun exportHistoryDao(): ExportHistoryDao
    abstract fun processingJobDao(): ProcessingJobDao
    abstract fun aiModelDao(): AiModelDao
}

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    private val MIGRATION_1_2 = object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE ai_models ADD COLUMN downloadUrl TEXT")
            db.execSQL("ALTER TABLE ai_models ADD COLUMN modelFormat TEXT NOT NULL DEFAULT 'GGML'")
            db.execSQL("ALTER TABLE ai_models ADD COLUMN downloadedBytes INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE ai_models ADD COLUMN errorMessage TEXT")
        }
    }

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): ViralCutDatabase =
        Room.databaseBuilder(
            context,
            ViralCutDatabase::class.java,
            "viralcut_ai.db"
        ).addMigrations(MIGRATION_1_2)
            .build()

    @Provides
    fun provideProjectDao(db: ViralCutDatabase): ProjectDao = db.projectDao()

    @Provides
    fun provideClipCandidateDao(db: ViralCutDatabase): ClipCandidateDao = db.clipCandidateDao()

    @Provides
    fun provideExportHistoryDao(db: ViralCutDatabase): ExportHistoryDao = db.exportHistoryDao()

    @Provides
    fun provideProcessingJobDao(db: ViralCutDatabase): ProcessingJobDao = db.processingJobDao()

    @Provides
    fun provideAiModelDao(db: ViralCutDatabase): AiModelDao = db.aiModelDao()
}
