package com.viralcut.ai.core.modelmanager

import com.viralcut.ai.core.common.di.IoDispatcher
import com.viralcut.ai.core.common.model.StorageStatus
import com.viralcut.ai.core.storage.StorageManager
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

data class ModelStorageCheck(
    val availableBytes: Long,
    val requiredBytes: Long,
    val downloadSizeBytes: Long,
    val safetyMarginBytes: Long,
    val hasEnoughSpace: Boolean
)

@Singleton
class ModelStorageManager @Inject constructor(
    private val storageManager: StorageManager,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher
) {
    companion object {
        const val DEFAULT_SAFETY_MARGIN_BYTES: Long = 250L * 1024L * 1024L
    }

    fun modelsDirectory(): File = storageManager.modelsDirectory()

    fun targetModelFile(modelId: String, format: ModelFormat): File {
        val ext = when (format) {
            ModelFormat.GGML -> "bin"
            ModelFormat.GGUF -> "gguf"
        }
        return File(modelsDirectory(), "$modelId.$ext")
    }

    fun partialDownloadFile(modelId: String): File {
        return File(modelsDirectory(), "$modelId.part")
    }

    suspend fun getStorageStatus(): StorageStatus = storageManager.getStorageStatus()

    suspend fun checkStorageForDownload(
        downloadSizeBytes: Long,
        alreadyDownloadedBytes: Long = 0L
    ): ModelStorageCheck = withContext(ioDispatcher) {
        val status = storageManager.getStorageStatus()
        val remainingDownload = (downloadSizeBytes - alreadyDownloadedBytes).coerceAtLeast(0L)
        val required = remainingDownload + DEFAULT_SAFETY_MARGIN_BYTES
        ModelStorageCheck(
            availableBytes = status.availableBytes,
            requiredBytes = required,
            downloadSizeBytes = downloadSizeBytes,
            safetyMarginBytes = DEFAULT_SAFETY_MARGIN_BYTES,
            hasEnoughSpace = status.availableBytes >= required
        )
    }

    suspend fun deleteModelFiles(modelId: String, localFilePath: String?): Boolean =
        withContext(ioDispatcher) {
            var deletedAny = false
            if (!localFilePath.isNullOrBlank()) {
                val f = File(localFilePath)
                if (f.exists() && f.delete()) {
                    deletedAny = true
                }
            }
            val part = partialDownloadFile(modelId)
            if (part.exists() && part.delete()) {
                deletedAny = true
            }
            deletedAny
        }
}
