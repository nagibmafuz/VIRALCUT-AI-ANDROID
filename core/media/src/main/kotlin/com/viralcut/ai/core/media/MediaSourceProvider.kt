package com.viralcut.ai.core.media

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import com.viralcut.ai.core.common.di.IoDispatcher
import com.viralcut.ai.core.common.model.MediaSourceType
import com.viralcut.ai.core.common.model.ProcessingEligibility
import com.viralcut.ai.core.common.model.VideoMetadata
import com.viralcut.ai.core.storage.StorageManager
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

sealed class MediaSourceRequest {
    data class LocalUserMedia(val uriString: String) : MediaSourceRequest()
    data class AuthorizedRemoteMedia(val url: String, val title: String?) : MediaSourceRequest()
}

interface MediaSourceProvider {
    fun supports(request: MediaSourceRequest): Boolean
    suspend fun inspect(request: MediaSourceRequest): Result<VideoMetadata>
}

@Singleton
class LocalVideoSourceProvider @Inject constructor(
    @ApplicationContext private val context: Context,
    private val storageManager: StorageManager,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher
) : MediaSourceProvider {

    override fun supports(request: MediaSourceRequest): Boolean =
        request is MediaSourceRequest.LocalUserMedia

    override suspend fun inspect(request: MediaSourceRequest): Result<VideoMetadata> =
        withContext(ioDispatcher) {
            val localRequest = request as? MediaSourceRequest.LocalUserMedia
                ?: return@withContext Result.failure(IllegalArgumentException("Unsupported request"))

            val uri = runCatching { Uri.parse(localRequest.uriString) }.getOrNull()
                ?: return@withContext Result.failure(IllegalArgumentException("Invalid media URI"))

            storageManager.tryTakePersistableReadPermission(uri)

            val (displayName, fileSizeBytes) = queryDisplayNameAndSize(uri)
            val mimeType = context.contentResolver.getType(uri)

            val retriever = MediaMetadataRetriever()
            var durationMs: Long? = null
            var width: Int? = null
            var height: Int? = null
            var captureFps: Float? = null
            var thumbnailPath: String? = null

            try {
                retriever.setDataSource(context, uri)
                durationMs = retriever.extractMetadata(
                    MediaMetadataRetriever.METADATA_KEY_DURATION
                )?.toLongOrNull()

                val rawWidth = retriever.extractMetadata(
                    MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH
                )?.toIntOrNull()
                val rawHeight = retriever.extractMetadata(
                    MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT
                )?.toIntOrNull()
                val rotation = retriever.extractMetadata(
                    MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION
                )?.toIntOrNull() ?: 0

                if (rawWidth != null && rawHeight != null) {
                    if (rotation == 90 || rotation == 270) {
                        width = rawHeight
                        height = rawWidth
                    } else {
                        width = rawWidth
                        height = rawHeight
                    }
                }

                captureFps = retriever.extractMetadata(
                    MediaMetadataRetriever.METADATA_KEY_CAPTURE_FRAMERATE
                )?.toFloatOrNull()

                val frameBitmap = retriever.getFrameAtTime(
                    1_000_000L.coerceAtMost(((durationMs ?: 2_000L) * 1000L) / 2L),
                    MediaMetadataRetriever.OPTION_CLOSEST_SYNC
                )
                if (frameBitmap != null) {
                    thumbnailPath = saveThumbnailBitmap(frameBitmap)
                    frameBitmap.recycle()
                }
            } catch (e: Exception) {
                return@withContext Result.failure(
                    IllegalStateException("Unable to decode local video metadata: ${e.message}", e)
                )
            } finally {
                runCatching { retriever.release() }
            }

            val resolvedFps = captureFps ?: extractTrackFrameRate(uri)
            val isSupportedContainer = durationMs != null && durationMs > 0L

            Result.success(
                VideoMetadata(
                    title = displayName ?: "Imported Video",
                    sourceUri = localRequest.uriString,
                    sourceType = MediaSourceType.LOCAL_FILE,
                    durationMs = durationMs,
                    width = width,
                    height = height,
                    frameRate = resolvedFps,
                    fileSizeBytes = fileSizeBytes,
                    mimeType = mimeType,
                    thumbnailUri = thumbnailPath?.let { Uri.fromFile(File(it)).toString() },
                    eligibility = if (isSupportedContainer) {
                        ProcessingEligibility.ELIGIBLE
                    } else {
                        ProcessingEligibility.INVALID_SOURCE
                    },
                    eligibilityReason = if (isSupportedContainer) {
                        "Local video verified via direct URI access (zero full-file copy)."
                    } else {
                        "Video duration could not be read or file is not a supported media stream."
                    }
                )
            )
        }

    private fun queryDisplayNameAndSize(uri: Uri): Pair<String?, Long?> {
        var name: String? = null
        var size: Long? = null
        runCatching {
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (nameIndex >= 0) {
                        name = cursor.getString(nameIndex)
                    }
                    val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (sizeIndex >= 0 && !cursor.isNull(sizeIndex)) {
                        size = cursor.getLong(sizeIndex)
                    }
                }
            }
        }
        return name to size
    }

    private fun extractTrackFrameRate(uri: Uri): Float? {
        val extractor = MediaExtractor()
        return try {
            extractor.setDataSource(context, uri, null)
            for (i in 0 until extractor.trackCount) {
                val format = extractor.getTrackFormat(i)
                val mime = format.getString(MediaFormat.KEY_MIME).orEmpty()
                if (mime.startsWith("video/") && format.containsKey(MediaFormat.KEY_FRAME_RATE)) {
                    return runCatching { format.getInteger(MediaFormat.KEY_FRAME_RATE).toFloat() }
                        .recoverCatching { format.getFloat(MediaFormat.KEY_FRAME_RATE) }
                        .getOrNull()
                }
            }
            null
        } catch (_: Exception) {
            null
        } finally {
            runCatching { extractor.release() }
        }
    }

    private fun saveThumbnailBitmap(bitmap: Bitmap): String? {
        return runCatching {
            val outFile = File(
                storageManager.workingCacheDirectory(),
                "thumb_${UUID.randomUUID()}.jpg"
            )
            FileOutputStream(outFile).use { stream ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 85, stream)
            }
            outFile.absolutePath
        }.getOrNull()
    }
}

@Singleton
class AuthorizedRemoteMediaSourceProvider @Inject constructor(
    private val okHttpClient: OkHttpClient,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher
) : MediaSourceProvider {

    override fun supports(request: MediaSourceRequest): Boolean =
        request is MediaSourceRequest.AuthorizedRemoteMedia

    override suspend fun inspect(request: MediaSourceRequest): Result<VideoMetadata> =
        withContext(ioDispatcher) {
            val remote = request as? MediaSourceRequest.AuthorizedRemoteMedia
                ?: return@withContext Result.failure(IllegalArgumentException("Unsupported request"))

            val req = runCatching { Request.Builder().url(remote.url).head().build() }
                .getOrElse {
                    return@withContext Result.failure(IllegalArgumentException("Invalid remote URL"))
                }

            try {
                okHttpClient.newCall(req).execute().use { response ->
                    if (!response.isSuccessful) {
                        return@withContext Result.failure(
                            IllegalStateException("Authorized source returned HTTP ${response.code}")
                        )
                    }
                    val contentType = response.header("Content-Type").orEmpty().lowercase()
                    if (!contentType.startsWith("video/")) {
                        return@withContext Result.failure(
                            IllegalStateException(
                                "URL does not serve a direct video stream (Content-Type: ${contentType.ifBlank { "unknown" }})."
                            )
                        )
                    }
                    val contentLength = response.header("Content-Length")?.toLongOrNull()
                    Result.success(
                        VideoMetadata(
                            title = remote.title?.takeIf { it.isNotBlank() } ?: "Authorized Remote Video",
                            sourceUri = remote.url,
                            sourceType = MediaSourceType.AUTHORIZED_URL,
                            durationMs = null,
                            width = null,
                            height = null,
                            frameRate = null,
                            fileSizeBytes = contentLength,
                            mimeType = contentType,
                            thumbnailUri = null,
                            eligibility = ProcessingEligibility.ELIGIBLE,
                            eligibilityReason = "Authorized direct video source verified ($contentType)."
                        )
                    )
                }
            } catch (e: Exception) {
                Result.failure(
                    IllegalStateException("Could not verify authorized media URL: ${e.message}", e)
                )
            }
        }
}

@Singleton
class MediaSourceResolver @Inject constructor(
    private val providers: Set<@JvmSuppressWildcards MediaSourceProvider>
) {
    suspend fun inspect(request: MediaSourceRequest): Result<VideoMetadata> {
        val provider = providers.firstOrNull { it.supports(request) }
            ?: return Result.failure(IllegalStateException("No MediaSourceProvider registered for $request"))
        return provider.inspect(request)
    }

    suspend fun inspectLocalUri(uriString: String): Result<VideoMetadata> {
        return inspect(MediaSourceRequest.LocalUserMedia(uriString))
    }
}

@Module
@InstallIn(SingletonComponent::class)
abstract class MediaModule {
    @Binds
    @IntoSet
    abstract fun bindLocalMediaSourceProvider(
        impl: LocalVideoSourceProvider
    ): MediaSourceProvider

    @Binds
    @IntoSet
    abstract fun bindAuthorizedRemoteMediaSourceProvider(
        impl: AuthorizedRemoteMediaSourceProvider
    ): MediaSourceProvider
}
