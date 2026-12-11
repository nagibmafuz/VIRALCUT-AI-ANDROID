package com.viralcut.ai.core.modelmanager

import android.app.ActivityManager
import android.content.Context
import com.viralcut.ai.core.common.di.IoDispatcher
import com.viralcut.ai.core.database.dao.AiModelDao
import com.viralcut.ai.core.database.entity.AiModelEntity
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File
import java.io.RandomAccessFile
import java.security.MessageDigest
import javax.inject.Inject
import javax.inject.Singleton

enum class ModelCategory(val displayName: String) {
    SPEECH_RECOGNITION("Speech Recognition"),
    TEXT_INTELLIGENCE("Text Intelligence"),
    TRANSLATION("Translation"),
    VISION_ANALYSIS("Vision Analysis")
}

enum class ModelFormat {
    GGML,
    GGUF
}

enum class ModelInstallStatus(val label: String) {
    NOT_INSTALLED("Not Downloaded"),
    DOWNLOADING("Downloading"),
    PAUSED("Paused"),
    INSTALLED("Installed & Verified (Runtime Pending)"),
    FAILED("Download / Verification Failed"),
    CATALOG_ONLY("Catalog Only (No Direct Single-File Download)")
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
    val downloadUrl: String?,
    val modelFormat: ModelFormat,
    val downloadedBytes: Long,
    val localFilePath: String?,
    val checksumSha256: String?,
    val status: ModelInstallStatus,
    val progressPercent: Int,
    val errorMessage: String?
) {
    val isDownloadable: Boolean get() = !downloadUrl.isNullOrBlank()
}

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

    /**
     * Validates the binary container header so HTML error pages or truncated files
     * are rejected even when HTTP 200 was returned.
     */
    fun validateModelFormat(file: File, format: ModelFormat): Boolean {
        if (!file.exists() || !file.isFile || file.length() < 4L) return false
        return runCatching {
            val header = ByteArray(4)
            RandomAccessFile(file, "r").use { raf ->
                raf.readFully(header)
            }
            val magicAscii = String(header, Charsets.US_ASCII)
            when (format) {
                ModelFormat.GGUF -> magicAscii == "GGUF"
                ModelFormat.GGML -> {
                    // whisper.cpp GGML variants use "lmgg", "tjgg", "fmgg" (little-endian) or ASCII "ggml"/"ggjt"/"ggmf"
                    val le = (header[0].toInt() and 0xFF) or
                        ((header[1].toInt() and 0xFF) shl 8) or
                        ((header[2].toInt() and 0xFF) shl 16) or
                        ((header[3].toInt() and 0xFF) shl 24)
                    le == 0x67676d6c || le == 0x67676a74 || le == 0x67676d66 ||
                        magicAscii == "ggml" || magicAscii == "ggjt" || magicAscii == "ggmf" ||
                        magicAscii == "GGUF"
                }
            }
        }.getOrDefault(false)
    }
}

typealias ModelCatalogRepository = ModelRepository

@Singleton
class ModelRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val aiModelDao: AiModelDao,
    private val modelStorageManager: ModelStorageManager,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher
) {
    fun observeModels(): Flow<List<ManagedAiModel>> =
        aiModelDao.observeAllModels().map { list ->
            list.map { entity -> entity.toDomain() }
        }

    suspend fun getModel(modelId: String): ManagedAiModel? = withContext(ioDispatcher) {
        aiModelDao.getModelById(modelId)?.toDomain()
    }

    suspend fun ensureCatalogSeeded() = withContext(ioDispatcher) {
        val defaults = defaultCatalogEntities()
        if (aiModelDao.countModels() == 0) {
            aiModelDao.upsertModels(defaults)
            return@withContext
        }
        // Upgrade existing v1 rows cleanly without clobbering installed files or active downloads
        defaults.forEach { defaultEntity ->
            val existing = aiModelDao.getModelById(defaultEntity.id)
            if (existing == null) {
                aiModelDao.upsertModel(defaultEntity)
            } else if (existing.downloadUrl == null && defaultEntity.downloadUrl != null) {
                val restoredStatus = if (existing.localFilePath != null && File(existing.localFilePath).exists()) {
                    ModelInstallStatus.INSTALLED.name
                } else {
                    ModelInstallStatus.NOT_INSTALLED.name
                }
                aiModelDao.upsertModel(
                    existing.copy(
                        downloadUrl = defaultEntity.downloadUrl,
                        modelFormat = defaultEntity.modelFormat,
                        status = restoredStatus
                    )
                )
            }
        }
    }

    suspend fun updateDownloadState(
        modelId: String,
        status: ModelInstallStatus,
        progressPercent: Int,
        downloadedBytes: Long,
        errorMessage: String? = null
    ) = withContext(ioDispatcher) {
        aiModelDao.updateDownloadState(
            id = modelId,
            status = status.name,
            progressPercent = progressPercent.coerceIn(0, 100),
            downloadedBytes = downloadedBytes.coerceAtLeast(0L),
            errorMessage = errorMessage
        )
    }

    suspend fun markInstalled(
        modelId: String,
        localFilePath: String,
        installedSizeBytes: Long,
        sha256Hex: String
    ) = withContext(ioDispatcher) {
        val existing = aiModelDao.getModelById(modelId) ?: return@withContext
        aiModelDao.upsertModel(
            existing.copy(
                localFilePath = localFilePath,
                installedSizeBytes = installedSizeBytes,
                downloadedBytes = installedSizeBytes,
                checksumSha256 = sha256Hex,
                status = ModelInstallStatus.INSTALLED.name,
                progressPercent = 100,
                errorMessage = null
            )
        )
    }

    suspend fun resetToNotInstalled(modelId: String) = withContext(ioDispatcher) {
        val existing = aiModelDao.getModelById(modelId) ?: return@withContext
        val resetStatus = if (existing.downloadUrl.isNullOrBlank()) {
            ModelInstallStatus.CATALOG_ONLY.name
        } else {
            ModelInstallStatus.NOT_INSTALLED.name
        }
        aiModelDao.upsertModel(
            existing.copy(
                localFilePath = null,
                installedSizeBytes = null,
                downloadedBytes = 0L,
                checksumSha256 = null,
                status = resetStatus,
                progressPercent = 0,
                errorMessage = null
            )
        )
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
        return modelStorageManager.checkStorageForDownload(downloadSizeBytes).hasEnoughSpace
    }

    private fun AiModelEntity.toDomain(): ManagedAiModel {
        val installedFile = localFilePath?.let { File(it) }?.takeIf { it.exists() && it.isFile }
        val actualInstalledBytes = installedFile?.length()
        val format = runCatching { ModelFormat.valueOf(modelFormat) }.getOrDefault(ModelFormat.GGML)

        val resolvedStatus = when {
            actualInstalledBytes != null -> ModelInstallStatus.INSTALLED
            downloadUrl.isNullOrBlank() -> ModelInstallStatus.CATALOG_ONLY
            status == ModelInstallStatus.INSTALLED.name && actualInstalledBytes == null ->
                ModelInstallStatus.NOT_INSTALLED
            else -> runCatching { ModelInstallStatus.valueOf(status) }
                .getOrDefault(ModelInstallStatus.NOT_INSTALLED)
        }

        return ManagedAiModel(
            id = id,
            name = name,
            category = runCatching { ModelCategory.valueOf(category) }
                .getOrDefault(ModelCategory.SPEECH_RECOGNITION),
            purpose = purpose,
            downloadSizeBytes = downloadSizeBytes,
            installedSizeBytes = actualInstalledBytes,
            requiredRamMb = requiredRamMb,
            languageSupport = languageSupport,
            license = license,
            officialRepoUrl = officialRepoUrl,
            downloadUrl = downloadUrl,
            modelFormat = format,
            downloadedBytes = downloadedBytes,
            localFilePath = localFilePath,
            checksumSha256 = checksumSha256,
            status = resolvedStatus,
            progressPercent = progressPercent,
            errorMessage = errorMessage
        )
    }

    private fun defaultCatalogEntities(): List<AiModelEntity> = listOf(
        AiModelEntity(
            id = "whisper-tiny-q5",
            name = "Whisper Tiny (q5_1 GGML)",
            category = ModelCategory.SPEECH_RECOGNITION.name,
            purpose = "Fast offline speech-to-text transcription and word timing",
            downloadSizeBytes = 32_153_600L,
            installedSizeBytes = null,
            requiredRamMb = 350,
            languageSupport = "Multilingual (en, en-CA, fr, fr-CA, bn, es, ru, de, pt, hi, ar)",
            license = "MIT (OpenAI Whisper / whisper.cpp)",
            officialRepoUrl = "https://huggingface.co/ggerganov/whisper.cpp",
            downloadUrl = "https://huggingface.co/ggerganov/whisper.cpp/resolve/main/ggml-tiny-q5_1.bin",
            modelFormat = ModelFormat.GGML.name,
            downloadedBytes = 0L,
            localFilePath = null,
            checksumSha256 = null,
            status = ModelInstallStatus.NOT_INSTALLED.name,
            progressPercent = 0,
            errorMessage = null
        ),
        AiModelEntity(
            id = "whisper-base-q5",
            name = "Whisper Base (q5_1 GGML)",
            category = ModelCategory.SPEECH_RECOGNITION.name,
            purpose = "Higher-accuracy multilingual offline transcription for captions",
            downloadSizeBytes = 59_700_000L,
            installedSizeBytes = null,
            requiredRamMb = 550,
            languageSupport = "Multilingual (en, en-CA, fr, fr-CA, bn, es, ru, de, pt, hi, ar)",
            license = "MIT (OpenAI Whisper / whisper.cpp)",
            officialRepoUrl = "https://huggingface.co/ggerganov/whisper.cpp",
            downloadUrl = "https://huggingface.co/ggerganov/whisper.cpp/resolve/main/ggml-base-q5_1.bin",
            modelFormat = ModelFormat.GGML.name,
            downloadedBytes = 0L,
            localFilePath = null,
            checksumSha256 = null,
            status = ModelInstallStatus.NOT_INSTALLED.name,
            progressPercent = 0,
            errorMessage = null
        ),
        AiModelEntity(
            id = "whisper-small-q5",
            name = "Whisper Small (q5_1 GGML)",
            category = ModelCategory.SPEECH_RECOGNITION.name,
            purpose = "High-accuracy multilingual speech recognition for creator dialogue",
            downloadSizeBytes = 190_000_000L,
            installedSizeBytes = null,
            requiredRamMb = 1100,
            languageSupport = "Multilingual (en, en-CA, fr, fr-CA, bn, es, ru, de, pt, hi, ar)",
            license = "MIT (OpenAI Whisper / whisper.cpp)",
            officialRepoUrl = "https://huggingface.co/ggerganov/whisper.cpp",
            downloadUrl = "https://huggingface.co/ggerganov/whisper.cpp/resolve/main/ggml-small-q5_1.bin",
            modelFormat = ModelFormat.GGML.name,
            downloadedBytes = 0L,
            localFilePath = null,
            checksumSha256 = null,
            status = ModelInstallStatus.NOT_INSTALLED.name,
            progressPercent = 0,
            errorMessage = null
        ),
        AiModelEntity(
            id = "qwen25-0.5b-instruct-q4",
            name = "Qwen 2.5 0.5B Instruct (Q4_K_M GGUF)",
            category = ModelCategory.TEXT_INTELLIGENCE.name,
            purpose = "Lightweight on-device highlight scoring and hook title suggestions",
            downloadSizeBytes = 491_000_000L,
            installedSizeBytes = null,
            requiredRamMb = 1200,
            languageSupport = "Multilingual (29+ languages)",
            license = "Apache 2.0 (Qwen)",
            officialRepoUrl = "https://huggingface.co/Qwen/Qwen2.5-0.5B-Instruct-GGUF",
            downloadUrl = "https://huggingface.co/Qwen/Qwen2.5-0.5B-Instruct-GGUF/resolve/main/qwen2.5-0.5b-instruct-q4_k_m.gguf",
            modelFormat = ModelFormat.GGUF.name,
            downloadedBytes = 0L,
            localFilePath = null,
            checksumSha256 = null,
            status = ModelInstallStatus.NOT_INSTALLED.name,
            progressPercent = 0,
            errorMessage = null
        ),
        AiModelEntity(
            id = "qwen25-1.5b-instruct-q4",
            name = "Qwen 2.5 1.5B Instruct (Q4_K_M GGUF)",
            category = ModelCategory.TEXT_INTELLIGENCE.name,
            purpose = "Higher-reasoning on-device highlight scoring & caption cleanup",
            downloadSizeBytes = 1_120_000_000L,
            installedSizeBytes = null,
            requiredRamMb = 2400,
            languageSupport = "Multilingual (29+ languages)",
            license = "Apache 2.0 (Qwen)",
            officialRepoUrl = "https://huggingface.co/Qwen/Qwen2.5-1.5B-Instruct-GGUF",
            downloadUrl = "https://huggingface.co/Qwen/Qwen2.5-1.5B-Instruct-GGUF/resolve/main/qwen2.5-1.5b-instruct-q4_k_m.gguf",
            modelFormat = ModelFormat.GGUF.name,
            downloadedBytes = 0L,
            localFilePath = null,
            checksumSha256 = null,
            status = ModelInstallStatus.NOT_INSTALLED.name,
            progressPercent = 0,
            errorMessage = null
        ),
        AiModelEntity(
            id = "offline-translation-nllb",
            name = "Offline Multilingual Translation (NLLB-200)",
            category = ModelCategory.TRANSLATION.name,
            purpose = "Offline caption translation (requires multi-file tokenizer + CTranslate2 bundle)",
            downloadSizeBytes = 600_000_000L,
            installedSizeBytes = null,
            requiredRamMb = 1400,
            languageSupport = "en, fr, es, de, pt, ru, bn, hi, ar",
            license = "CC-BY-NC 4.0 (Meta NLLB)",
            officialRepoUrl = "https://huggingface.co/facebook/nllb-200-distilled-600M",
            downloadUrl = null,
            modelFormat = ModelFormat.GGUF.name,
            downloadedBytes = 0L,
            localFilePath = null,
            checksumSha256 = null,
            status = ModelInstallStatus.CATALOG_ONLY.name,
            progressPercent = 0,
            errorMessage = null
        )
    )
}
