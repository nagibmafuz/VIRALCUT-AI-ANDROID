package com.viralcut.ai.core.modelmanager

import android.app.ActivityManager
import android.content.Context
import com.viralcut.ai.core.common.di.IoDispatcher
import com.viralcut.ai.core.database.dao.AiModelDao
import com.viralcut.ai.core.database.entity.AiModelEntity
import com.viralcut.ai.core.storage.StorageManager
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest
import javax.inject.Inject
import javax.inject.Singleton

enum class ModelCategory(val displayName: String) {
    SPEECH_RECOGNITION("Speech Recognition"),
    TEXT_INTELLIGENCE("Text Intelligence"),
    TRANSLATION("Translation"),
    VISION_ANALYSIS("Vision Analysis")
}

enum class ModelInstallStatus(val label: String) {
    NOT_INSTALLED("Not Downloaded"),
    RUNTIME_NOT_BUNDLED("Catalog Ready (Phase 3 Runtime Pending)"),
    DOWNLOADING("Downloading"),
    PAUSED("Paused"),
    INSTALLED("Installed & Verified"),
    FAILED("Verification Failed")
}

data class ManagedAiModel(
    val id: String,
    val name: String,
    val category: ModelCategory,
    val purpose: String,
    val downloadSizeBytes: Long,
    val installedSizeBytes: Long?,
    val requiredRamMb: Int,
    val languageSupport: String,
    val license: String,
    val officialRepoUrl: String,
    val localFilePath: String?,
    val checksumSha256: String?,
    val status: ModelInstallStatus,
    val progressPercent: Int
)

data class DeviceMemoryInfo(
    val totalRamBytes: Long,
    val availableRamBytes: Long
)

object ModelIntegrityVerifier {
    fun sha256Hex(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().buffered().use { input ->
            val buffer = ByteArray(8192)
            var read = input.read(buffer)
            while (read >= 0) {
                if (read > 0) digest.update(buffer, 0, read)
                read = input.read(buffer)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    fun verifyFileChecksum(file: File, expectedSha256Hex: String): Boolean {
        if (!file.exists() || !file.isFile) return false
        val actual = sha256Hex(file)
        return actual.equals(expectedSha256Hex.trim(), ignoreCase = true)
    }
}

@Singleton
class ModelCatalogRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val aiModelDao: AiModelDao,
    private val storageManager: StorageManager,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher
) {
    fun observeModels(): Flow<List<ManagedAiModel>> =
        aiModelDao.observeAllModels().map { list ->
            list.map { entity ->
                val actualInstalledBytes = entity.localFilePath
                    ?.let { File(it) }
                    ?.takeIf { it.exists() && it.isFile }
                    ?.length()

                val resolvedStatus = when {
                    actualInstalledBytes != null -> ModelInstallStatus.INSTALLED
                    else -> runCatching { ModelInstallStatus.valueOf(entity.status) }
                        .getOrDefault(ModelInstallStatus.RUNTIME_NOT_BUNDLED)
                }

                ManagedAiModel(
                    id = entity.id,
                    name = entity.name,
                    category = runCatching { ModelCategory.valueOf(entity.category) }
                        .getOrDefault(ModelCategory.SPEECH_RECOGNITION),
                    purpose = entity.purpose,
                    downloadSizeBytes = entity.downloadSizeBytes,
                    installedSizeBytes = actualInstalledBytes,
                    requiredRamMb = entity.requiredRamMb,
                    languageSupport = entity.languageSupport,
                    license = entity.license,
                    officialRepoUrl = entity.officialRepoUrl,
                    localFilePath = entity.localFilePath,
                    checksumSha256 = entity.checksumSha256,
                    status = resolvedStatus,
                    progressPercent = entity.progressPercent
                )
            }
        }

    suspend fun ensureCatalogSeeded() = withContext(ioDispatcher) {
        if (aiModelDao.countModels() > 0) return@withContext
        aiModelDao.upsertModels(defaultCatalogEntities())
    }

    suspend fun getDeviceMemoryInfo(): DeviceMemoryInfo = withContext(ioDispatcher) {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val info = ActivityManager.MemoryInfo()
        am.getMemoryInfo(info)
        DeviceMemoryInfo(
            totalRamBytes = info.totalMem,
            availableRamBytes = info.availMem
        )
    }

    suspend fun hasEnoughStorageForModel(downloadSizeBytes: Long): Boolean {
        val storage = storageManager.getStorageStatus()
        val safetyMarginBytes = 250L * 1024L * 1024L
        return storage.availableBytes > (downloadSizeBytes + safetyMarginBytes)
    }

    private fun defaultCatalogEntities(): List<AiModelEntity> = listOf(
        AiModelEntity(
            id = "whisper-tiny-q5",
            name = "Whisper Tiny (Quantized GGML)",
            category = ModelCategory.SPEECH_RECOGNITION.name,
            purpose = "Fast offline speech-to-text transcription and word timing",
            downloadSizeBytes = 32L * 1024L * 1024L,
            installedSizeBytes = null,
            requiredRamMb = 350,
            languageSupport = "Multilingual (en, en-CA, fr, fr-CA, bn, es, ru, de, pt, hi, ar)",
            license = "MIT (OpenAI Whisper / whisper.cpp)",
            officialRepoUrl = "https://huggingface.co/ggerganov/whisper.cpp",
            localFilePath = null,
            checksumSha256 = null,
            status = ModelInstallStatus.RUNTIME_NOT_BUNDLED.name,
            progressPercent = 0
        ),
        AiModelEntity(
            id = "whisper-base-q5",
            name = "Whisper Base (Quantized GGML)",
            category = ModelCategory.SPEECH_RECOGNITION.name,
            purpose = "Higher-accuracy multilingual offline transcription for captions",
            downloadSizeBytes = 60L * 1024L * 1024L,
            installedSizeBytes = null,
            requiredRamMb = 550,
            languageSupport = "Multilingual (en, en-CA, fr, fr-CA, bn, es, ru, de, pt, hi, ar)",
            license = "MIT (OpenAI Whisper / whisper.cpp)",
            officialRepoUrl = "https://huggingface.co/ggerganov/whisper.cpp",
            localFilePath = null,
            checksumSha256 = null,
            status = ModelInstallStatus.RUNTIME_NOT_BUNDLED.name,
            progressPercent = 0
        ),
        AiModelEntity(
            id = "qwen-small-instruct-gguf",
            name = "Qwen Small Quantized (GGUF)",
            category = ModelCategory.TEXT_INTELLIGENCE.name,
            purpose = "Sequential on-device highlight scoring and hook title suggestions",
            downloadSizeBytes = 950L * 1024L * 1024L,
            installedSizeBytes = null,
            requiredRamMb = 2200,
            languageSupport = "Multilingual",
            license = "Apache 2.0 (Verify exact model card before download)",
            officialRepoUrl = "https://huggingface.co/Qwen",
            localFilePath = null,
            checksumSha256 = null,
            status = ModelInstallStatus.RUNTIME_NOT_BUNDLED.name,
            progressPercent = 0
        ),
        AiModelEntity(
            id = "offline-translation-nllb",
            name = "Offline Multilingual Translation",
            category = ModelCategory.TRANSLATION.name,
            purpose = "Translate generated captions across supported creator languages",
            downloadSizeBytes = 600L * 1024L * 1024L,
            installedSizeBytes = null,
            requiredRamMb = 1400,
            languageSupport = "en, fr, es, de, pt, ru, bn, hi, ar",
            license = "CC-BY-NC / Model-specific (verify before integration)",
            officialRepoUrl = "https://huggingface.co/facebook",
            localFilePath = null,
            checksumSha256 = null,
            status = ModelInstallStatus.RUNTIME_NOT_BUNDLED.name,
            progressPercent = 0
        ),
        AiModelEntity(
            id = "vision-frame-analyzer",
            name = "Local Vision Frame Analyzer (Future)",
            category = ModelCategory.VISION_ANALYSIS.name,
            purpose = "Scene composition & facecam bounding-box detection (pending device test)",
            downloadSizeBytes = 420L * 1024L * 1024L,
            installedSizeBytes = null,
            requiredRamMb = 1600,
            languageSupport = "Visual frames",
            license = "Pending compatibility verification",
            officialRepoUrl = "https://github.com/ggml-org",
            localFilePath = null,
            checksumSha256 = null,
            status = ModelInstallStatus.RUNTIME_NOT_BUNDLED.name,
            progressPercent = 0
        )
    )
}
