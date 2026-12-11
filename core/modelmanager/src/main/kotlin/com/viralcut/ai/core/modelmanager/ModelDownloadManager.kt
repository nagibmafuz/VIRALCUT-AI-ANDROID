package com.viralcut.ai.core.modelmanager

import com.viralcut.ai.core.common.di.IoDispatcher
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.FileOutputStream
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

data class ActiveDownloadMetrics(
    val downloadedBytes: Long,
    val totalBytes: Long,
    val speedBytesPerSec: Long
)

@Singleton
class ModelDownloadManager @Inject constructor(
    private val okHttpClient: OkHttpClient,
    private val modelRepository: ModelRepository,
    private val storageManager: ModelStorageManager,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher
) {
    private val scope = CoroutineScope(SupervisorJob() + ioDispatcher)
    private val activeJobs = ConcurrentHashMap<String, Job>()
    private val pauseRequested = ConcurrentHashMap.newKeySet<String>()

    private val _liveMetrics = MutableStateFlow<Map<String, ActiveDownloadMetrics>>(emptyMap())
    val liveMetrics: StateFlow<Map<String, ActiveDownloadMetrics>> = _liveMetrics.asStateFlow()

    fun isDownloading(modelId: String): Boolean = activeJobs[modelId]?.isActive == true

    fun startOrResumeDownload(model: ManagedAiModel) {
        if (isDownloading(model.id)) return
        val url = model.downloadUrl?.trim()
        if (url.isNullOrBlank()) {
            scope.launch {
                modelRepository.updateDownloadState(
                    modelId = model.id,
                    status = ModelInstallStatus.FAILED,
                    progressPercent = 0,
                    downloadedBytes = 0L,
                    errorMessage = "No verified single-file download URL is configured for this model."
                )
            }
            return
        }
        if (!url.startsWith("https://", ignoreCase = true)) {
            scope.launch {
                modelRepository.updateDownloadState(
                    modelId = model.id,
                    status = ModelInstallStatus.FAILED,
                    progressPercent = 0,
                    downloadedBytes = 0L,
                    errorMessage = "Only HTTPS model downloads are permitted."
                )
            }
            return
        }

        pauseRequested.remove(model.id)
        val job = scope.launch {
            executeDownload(model, url)
        }
        activeJobs[model.id] = job
        job.invokeOnCompletion {
            activeJobs.remove(model.id)
            _liveMetrics.update { it - model.id }
        }
    }

    fun pauseDownload(modelId: String) {
        pauseRequested.add(modelId)
        activeJobs[modelId]?.cancel()
    }

    fun cancelDownload(modelId: String) {
        pauseRequested.remove(modelId)
        activeJobs[modelId]?.cancel()
        scope.launch {
            storageManager.deleteModelFiles(modelId, localFilePath = null)
            modelRepository.resetToNotInstalled(modelId)
        }
    }

    suspend fun deleteInstalledModel(model: ManagedAiModel) {
        activeJobs[model.id]?.cancel()
        storageManager.deleteModelFiles(model.id, model.localFilePath)
        modelRepository.resetToNotInstalled(model.id)
    }

    private suspend fun executeDownload(model: ManagedAiModel, url: String) {
        val partFile = storageManager.partialDownloadFile(model.id)
        val targetFile = storageManager.targetModelFile(model.id, model.modelFormat)

        val existingBytes = if (partFile.exists()) partFile.length() else 0L
        val storageCheck = storageManager.checkStorageForDownload(
            downloadSizeBytes = model.downloadSizeBytes,
            alreadyDownloadedBytes = existingBytes
        )
        if (!storageCheck.hasEnoughSpace) {
            modelRepository.updateDownloadState(
                modelId = model.id,
                status = ModelInstallStatus.FAILED,
                progressPercent = 0,
                downloadedBytes = existingBytes,
                errorMessage = "Insufficient free storage for ${model.name}."
            )
            return
        }

        val requestBuilder = Request.Builder().url(url).get()
        if (existingBytes > 0L) {
            requestBuilder.header("Range", "bytes=$existingBytes-")
        }

        modelRepository.updateDownloadState(
            modelId = model.id,
            status = ModelInstallStatus.DOWNLOADING,
            progressPercent = if (model.downloadSizeBytes > 0L) {
                ((existingBytes * 100L) / model.downloadSizeBytes).toInt().coerceIn(0, 99)
            } else {
                0
            },
            downloadedBytes = existingBytes,
            errorMessage = null
        )

        try {
            okHttpClient.newCall(requestBuilder.build()).execute().use { response ->
                val isPartial = response.code == 206
                if (!response.isSuccessful && response.code != 206) {
                    if (response.code == 416 && partFile.exists() && partFile.length() > 0L) {
                        // Range not satisfiable: restart cleanly from byte 0
                        partFile.delete()
                    }
                    modelRepository.updateDownloadState(
                        modelId = model.id,
                        status = ModelInstallStatus.FAILED,
                        progressPercent = 0,
                        downloadedBytes = if (partFile.exists()) partFile.length() else 0L,
                        errorMessage = "Download failed (HTTP ${response.code})."
                    )
                    return
                }

                val body = response.body ?: run {
                    modelRepository.updateDownloadState(
                        modelId = model.id,
                        status = ModelInstallStatus.FAILED,
                        progressPercent = 0,
                        downloadedBytes = existingBytes,
                        errorMessage = "Empty response body from model host."
                    )
                    return
                }

                val appendMode = isPartial && existingBytes > 0L
                val startOffset = if (appendMode) existingBytes else 0L
                val contentLength = body.contentLength()
                val totalBytes = when {
                    contentLength > 0L -> startOffset + contentLength
                    model.downloadSizeBytes > 0L -> model.downloadSizeBytes
                    else -> -1L
                }

                var downloaded = startOffset
                var lastPersistTimeMs = System.currentTimeMillis()
                var speedWindowStartMs = lastPersistTimeMs
                var speedWindowBytes = 0L

                body.byteStream().use { input ->
                    FileOutputStream(partFile, appendMode).use { output ->
                        val buffer = ByteArray(16 * 1024)
                        while (kotlinx.coroutines.currentCoroutineContext().isActive) {
                            val read = input.read(buffer)
                            if (read == -1) break
                            output.write(buffer, 0, read)
                            downloaded += read
                            speedWindowBytes += read

                            val now = System.currentTimeMillis()
                            val speedElapsed = (now - speedWindowStartMs).coerceAtLeast(1L)
                            if (now - lastPersistTimeMs >= 350L) {
                                val speedBps = (speedWindowBytes * 1000L) / speedElapsed
                                val pct = if (totalBytes > 0L) {
                                    ((downloaded * 100L) / totalBytes).toInt().coerceIn(0, 99)
                                } else {
                                    0
                                }
                                _liveMetrics.update {
                                    it + (model.id to ActiveDownloadMetrics(downloaded, totalBytes, speedBps))
                                }
                                modelRepository.updateDownloadState(
                                    modelId = model.id,
                                    status = ModelInstallStatus.DOWNLOADING,
                                    progressPercent = pct,
                                    downloadedBytes = downloaded,
                                    errorMessage = null
                                )
                                lastPersistTimeMs = now
                                if (speedElapsed >= 1500L) {
                                    speedWindowStartMs = now
                                    speedWindowBytes = 0L
                                }
                            }
                        }
                    }
                }

                // Verify completed size if server provided Content-Length
                if (totalBytes > 0L && downloaded != totalBytes) {
                    modelRepository.updateDownloadState(
                        modelId = model.id,
                        status = ModelInstallStatus.FAILED,
                        progressPercent = ((downloaded * 100L) / totalBytes).toInt().coerceIn(0, 99),
                        downloadedBytes = downloaded,
                        errorMessage = "Incomplete download: received $downloaded of $totalBytes bytes."
                    )
                    return
                }

                // Verify binary model format magic bytes before registering as installed
                if (!ModelIntegrityVerifier.validateModelFormat(partFile, model.modelFormat)) {
                    partFile.delete()
                    modelRepository.updateDownloadState(
                        modelId = model.id,
                        status = ModelInstallStatus.FAILED,
                        progressPercent = 0,
                        downloadedBytes = 0L,
                        errorMessage = "Integrity check failed: downloaded file is not a valid ${model.modelFormat.name} model."
                    )
                    return
                }

                val sha256 = ModelIntegrityVerifier.sha256Hex(partFile)
                if (!model.checksumSha256.isNullOrBlank() &&
                    !sha256.equals(model.checksumSha256, ignoreCase = true)
                ) {
                    partFile.delete()
                    modelRepository.updateDownloadState(
                        modelId = model.id,
                        status = ModelInstallStatus.FAILED,
                        progressPercent = 0,
                        downloadedBytes = 0L,
                        errorMessage = "SHA-256 checksum mismatch."
                    )
                    return
                }

                if (targetFile.exists()) {
                    targetFile.delete()
                }
                if (!partFile.renameTo(targetFile)) {
                    partFile.copyTo(targetFile, overwrite = true)
                    partFile.delete()
                }

                modelRepository.markInstalled(
                    modelId = model.id,
                    localFilePath = targetFile.absolutePath,
                    installedSizeBytes = targetFile.length(),
                    sha256Hex = sha256
                )
            }
        } catch (ce: CancellationException) {
            val currentBytes = if (partFile.exists()) partFile.length() else 0L
            val pct = if (model.downloadSizeBytes > 0L) {
                ((currentBytes * 100L) / model.downloadSizeBytes).toInt().coerceIn(0, 99)
            } else {
                0
            }
            if (pauseRequested.remove(model.id)) {
                modelRepository.updateDownloadState(
                    modelId = model.id,
                    status = ModelInstallStatus.PAUSED,
                    progressPercent = pct,
                    downloadedBytes = currentBytes,
                    errorMessage = null
                )
            }
            throw ce
        } catch (io: IOException) {
            val currentBytes = if (partFile.exists()) partFile.length() else 0L
            val pct = if (model.downloadSizeBytes > 0L) {
                ((currentBytes * 100L) / model.downloadSizeBytes).toInt().coerceIn(0, 99)
            } else {
                0
            }
            modelRepository.updateDownloadState(
                modelId = model.id,
                status = ModelInstallStatus.FAILED,
                progressPercent = pct,
                downloadedBytes = currentBytes,
                errorMessage = "Network error: ${io.message ?: "connection interrupted"}."
            )
        }
    }
}
