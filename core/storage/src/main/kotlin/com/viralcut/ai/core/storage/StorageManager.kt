package com.viralcut.ai.core.storage

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.StatFs
import com.viralcut.ai.core.common.di.IoDispatcher
import com.viralcut.ai.core.common.model.StorageStatus
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class StorageManager @Inject constructor(
    @ApplicationContext private val context: Context,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher
) {
    fun modelsDirectory(): File = File(context.filesDir, "ai_models").apply { mkdirs() }

    fun workingCacheDirectory(): File = File(context.cacheDir, "viralcut_work").apply { mkdirs() }

    suspend fun getStorageStatus(): StorageStatus = withContext(ioDispatcher) {
        val statFs = StatFs(context.filesDir.absolutePath)
        val available = statFs.availableBytes
        val total = statFs.totalBytes
        val cacheBytes = directorySizeBytes(context.cacheDir)
        val modelBytes = directorySizeBytes(modelsDirectory())
        StorageStatus(
            availableBytes = available,
            totalBytes = total,
            appCacheBytes = cacheBytes,
            modelsBytes = modelBytes
        )
    }

    suspend fun clearWorkingCache(): Long = withContext(ioDispatcher) {
        val dir = workingCacheDirectory()
        val freed = directorySizeBytes(dir)
        dir.listFiles()?.forEach { it.deleteRecursively() }
        freed
    }

    fun tryTakePersistableReadPermission(uri: Uri): Boolean {
        return runCatching {
            context.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
            true
        }.getOrDefault(false)
    }

    suspend fun isUriAccessible(uriString: String?): Boolean = withContext(ioDispatcher) {
        if (uriString.isNullOrBlank()) return@withContext false
        val uri = runCatching { Uri.parse(uriString) }.getOrNull() ?: return@withContext false
        if (uri.scheme == "file") {
            val path = uri.path ?: return@withContext false
            return@withContext File(path).exists()
        }
        runCatching {
            context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { true } ?: false
        }.getOrDefault(false)
    }

    private fun directorySizeBytes(root: File?): Long {
        if (root == null || !root.exists()) return 0L
        if (root.isFile) return root.length()
        return root.walkTopDown().filter { it.isFile }.sumOf { it.length() }
    }
}
