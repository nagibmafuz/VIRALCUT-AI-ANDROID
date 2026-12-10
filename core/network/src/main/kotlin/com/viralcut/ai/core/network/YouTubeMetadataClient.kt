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
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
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

sealed class YouTubeLookupResult {
    data class Success(
        val videoId: String,
        val canonicalUrl: String,
        val metadata: VideoMetadata
    ) : YouTubeLookupResult()

    data class Failure(
        val message: String,
        val isNetworkError: Boolean = false
    ) : YouTubeLookupResult()
}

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
            return@withContext YouTubeLookupResult.Failure(validation.reason)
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

        val oEmbedJson = try {
            okHttpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext YouTubeLookupResult.Failure(
                        "YouTube metadata lookup failed (HTTP ${response.code}). Check the video URL or visibility."
                    )
                }
                val body = response.body?.string().orEmpty()
                if (body.isBlank()) {
                    return@withContext YouTubeLookupResult.Failure("Received empty metadata response.")
                }
                JSONObject(body)
            }
        } catch (e: Exception) {
            return@withContext YouTubeLookupResult.Failure(
                message = "Unable to reach YouTube metadata service: ${e.message ?: "network unavailable"}",
                isNetworkError = true
            )
        }

        val title = oEmbedJson.optString("title").ifBlank { "YouTube Video (${valid.videoId})" }
        val author = oEmbedJson.optString("author_name").takeIf { it.isNotBlank() }
        val thumbnailUrl = oEmbedJson.optString("thumbnail_url")
            .takeIf { it.isNotBlank() }
            ?: "https://i.ytimg.com/vi/${valid.videoId}/hqdefault.jpg"

        val durationMs = if (!optionalApiKey.isNullOrBlank()) {
            fetchDurationFromOfficialDataApi(valid.videoId, optionalApiKey)
        } else {
            null
        }

        val eligibilityExplanation = buildString {
            append("Metadata verified via official YouTube oEmbed")
            if (durationMs == null) {
                append(" (duration requires an optional user-supplied YouTube Data API v3 key in Settings)")
            }
            append(". A YouTube URL does not provide direct downloadable MP4 access. ")
            append("Import your own local video file or attach an authorized media source to analyze and export clips.")
        }

        YouTubeLookupResult.Success(
            videoId = valid.videoId,
            canonicalUrl = valid.canonicalUrl,
            metadata = VideoMetadata(
                title = title,
                sourceUri = null,
                sourceType = MediaSourceType.YOUTUBE_URL,
                durationMs = durationMs,
                width = oEmbedJson.optInt("width").takeIf { it > 0 },
                height = oEmbedJson.optInt("height").takeIf { it > 0 },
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
                val json = JSONObject(body)
                val items = json.optJSONArray("items") ?: return null
                if (items.length() == 0) return null
                val isoDuration = items.getJSONObject(0)
                    .optJSONObject("contentDetails")
                    ?.optString("duration")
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
