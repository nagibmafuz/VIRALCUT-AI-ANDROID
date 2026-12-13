package com.viralcut.ai.core.network

import com.viralcut.ai.core.common.di.IoDispatcher
import com.viralcut.ai.core.common.model.MediaSourceType
import com.viralcut.ai.core.common.model.ProcessingEligibility
import com.viralcut.ai.core.common.model.VideoMetadata
import com.viralcut.ai.core.common.util.YouTubeUrlValidator
import com.viralcut.ai.core.common.util.YouTubeValidationResult
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {

    @Provides
    @Singleton
    fun provideOkHttpClient(): OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()
}

enum class YouTubeErrorKind {
    INVALID_URL,
    UNAVAILABLE_OR_PRIVATE,
    NETWORK_ERROR,
    SERVER_OR_PARSE_ERROR
}

sealed class YouTubeLookupResult {
    data class Success(
        val videoId: String,
        val originalUrl: String,
        val canonicalUrl: String,
        val metadata: VideoMetadata
    ) : YouTubeLookupResult()

    data class Failure(
        val message: String,
        val errorKind: YouTubeErrorKind,
        val httpCode: Int? = null
    ) : YouTubeLookupResult() {
        val isNetworkError: Boolean get() = errorKind == YouTubeErrorKind.NETWORK_ERROR
    }
}

private fun JsonObject.string(name: String): String? =
    this[name]?.jsonPrimitive?.contentOrNull

private fun JsonObject.int(name: String): Int? =
    this[name]?.jsonPrimitive?.intOrNull

@Singleton
class YouTubeMetadataClient @Inject constructor(
    private val okHttpClient: OkHttpClient,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher
) {
    suspend fun fetchMetadata(
        rawUrl: String,
        optionalApiKey: String? = null,
        oEmbedBaseUrl: String = "https://www.youtube.com/oembed"
    ): YouTubeLookupResult = withContext(ioDispatcher) {
        val validation = YouTubeUrlValidator.validate(rawUrl)
        if (validation is YouTubeValidationResult.Invalid) {
            return@withContext YouTubeLookupResult.Failure(
                message = validation.reason,
                errorKind = YouTubeErrorKind.INVALID_URL
            )
        }
        val valid = validation as YouTubeValidationResult.Valid

        val requestUrl = oEmbedBaseUrl.toHttpUrl().newBuilder()
            .addQueryParameter("url", valid.canonicalUrl)
            .addQueryParameter("format", "json")
            .build()

        val request = Request.Builder()
            .url(requestUrl)
            .get()
            .build()

        var oEmbedJson: JsonObject? = null
        try {
            okHttpClient.newCall(request).execute().use { response ->
                when {
                    response.code == 401 || response.code == 403 || response.code == 404 -> {
                        return@withContext YouTubeLookupResult.Failure(
                            message = "This video is private, restricted, or unavailable (HTTP ${response.code}).",
                            errorKind = YouTubeErrorKind.UNAVAILABLE_OR_PRIVATE,
                            httpCode = response.code
                        )
                    }
                    !response.isSuccessful -> {
                        return@withContext YouTubeLookupResult.Failure(
                            message = "YouTube metadata lookup failed (HTTP ${response.code}).",
                            errorKind = YouTubeErrorKind.SERVER_OR_PARSE_ERROR,
                            httpCode = response.code
                        )
                    }
                    else -> {
                        val body = response.body?.string().orEmpty()
                        if (body.isBlank()) {
                            return@withContext YouTubeLookupResult.Failure(
                                message = "Received an empty metadata response from YouTube oEmbed.",
                                errorKind = YouTubeErrorKind.SERVER_OR_PARSE_ERROR
                            )
                        }
                        oEmbedJson = runCatching {
                            Json.parseToJsonElement(body).jsonObject
                        }.getOrElse {
                            return@withContext YouTubeLookupResult.Failure(
                                message = "Received malformed metadata from YouTube oEmbed.",
                                errorKind = YouTubeErrorKind.SERVER_OR_PARSE_ERROR
                            )
                        }
                    }
                }
            }
        } catch (e: IOException) {
            return@withContext YouTubeLookupResult.Failure(
                message = "Network error while contacting YouTube oEmbed: ${e.message ?: "connection failed"}.",
                errorKind = YouTubeErrorKind.NETWORK_ERROR
            )
        } catch (e: Exception) {
            return@withContext YouTubeLookupResult.Failure(
                message = "Unexpected error during metadata lookup: ${e.message ?: "unknown error"}.",
                errorKind = YouTubeErrorKind.SERVER_OR_PARSE_ERROR
            )
        }

        val json = oEmbedJson ?: return@withContext YouTubeLookupResult.Failure(
            message = "Received malformed metadata from YouTube oEmbed.",
            errorKind = YouTubeErrorKind.SERVER_OR_PARSE_ERROR
        )
        val title = json.string("title")?.ifBlank { null }
            ?: "YouTube Video (${valid.videoId})"
        val author = json.string("author_name")
        val thumbnailUrl = json.string("thumbnail_url")
            ?: "https://i.ytimg.com/vi/${valid.videoId}/hqdefault.jpg"

        val durationMs = if (!optionalApiKey.isNullOrBlank()) {
            fetchDurationFromOfficialDataApi(valid.videoId, optionalApiKey)
        } else {
            null
        }

        val eligibilityExplanation =
            "Video information loaded — media file required. " +
                "oEmbed provides title, thumbnail, and creator metadata only (no direct MP4 stream). " +
                "Import your corresponding local or authorized video file to link media and start clipping."

        YouTubeLookupResult.Success(
            videoId = valid.videoId,
            originalUrl = valid.originalUrl,
            canonicalUrl = valid.canonicalUrl,
            metadata = VideoMetadata(
                title = title,
                sourceUri = null,
                sourceType = MediaSourceType.YOUTUBE_URL,
                durationMs = durationMs,
                width = json.int("width")?.takeIf { it > 0 },
                height = json.int("height")?.takeIf { it > 0 },
                frameRate = null,
                fileSizeBytes = null,
                mimeType = null,
                thumbnailUri = thumbnailUrl,
                authorName = author,
                eligibility = ProcessingEligibility.METADATA_ONLY_NO_DIRECT_MEDIA,
                eligibilityReason = eligibilityExplanation
            )
        )
    }

    private fun fetchDurationFromOfficialDataApi(videoId: String, apiKey: String): Long? {
        return runCatching {
            val url = "https://www.googleapis.com/youtube/v3/videos".toHttpUrl().newBuilder()
                .addQueryParameter("part", "contentDetails")
                .addQueryParameter("id", videoId)
                .addQueryParameter("key", apiKey)
                .build()
            val req = Request.Builder().url(url).get().build()
            okHttpClient.newCall(req).execute().use { response ->
                if (!response.isSuccessful) return null
                val body = response.body?.string() ?: return null
                val json = Json.parseToJsonElement(body).jsonObject
                val items = json["items"]?.jsonArray ?: return null
                val firstItem = items.firstOrNull()?.jsonObject ?: return null
                val isoDuration = firstItem["contentDetails"]
                    ?.jsonObject
                    ?.string("duration")
                    ?: return null
                parseIso8601DurationMs(isoDuration)
            }
        }.getOrNull()
    }

    companion object {
        fun parseIso8601DurationMs(iso: String): Long? {
            val regex = Regex("^PT(?:(\\d+)H)?(?:(\\d+)M)?(?:(\\d+)S)?$")
            val match = regex.matchEntire(iso.trim()) ?: return null
            val hours = match.groupValues[1].toLongOrNull() ?: 0L
            val minutes = match.groupValues[2].toLongOrNull() ?: 0L
            val seconds = match.groupValues[3].toLongOrNull() ?: 0L
            return (hours * 3600L + minutes * 60L + seconds) * 1000L
        }
    }
}
