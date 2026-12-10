package com.viralcut.ai.core.common.util

import java.net.URI

sealed class YouTubeValidationResult {
    data class Valid(
        val videoId: String,
        val canonicalUrl: String,
        val urlKind: YouTubeUrlKind,
        val startOffsetSeconds: Long?
    ) : YouTubeValidationResult()

    data class Invalid(val reason: String) : YouTubeValidationResult()
}

enum class YouTubeUrlKind {
    WATCH,
    SHORT_LINK,
    LIVE,
    SHORTS,
    EMBED
}

object YouTubeUrlValidator {
    private val VIDEO_ID_REGEX = Regex("^[A-Za-z0-9_-]{11}$")
    private val ALLOWED_HOSTS = setOf(
        "youtube.com",
        "www.youtube.com",
        "m.youtube.com",
        "music.youtube.com",
        "youtu.be",
        "www.youtu.be"
    )

    fun validate(rawInput: String): YouTubeValidationResult {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) {
            return YouTubeValidationResult.Invalid("Paste a YouTube video URL to validate.")
        }

        val normalized = if (!trimmed.startsWith("http://", ignoreCase = true) &&
            !trimmed.startsWith("https://", ignoreCase = true)
        ) {
            "https://$trimmed"
        } else {
            trimmed
        }

        val uri = try {
            URI(normalized)
        } catch (_: Exception) {
            return YouTubeValidationResult.Invalid("The URL format is not valid.")
        }

        val scheme = uri.scheme?.lowercase()
        if (scheme != "https" && scheme != "http") {
            return YouTubeValidationResult.Invalid("Only HTTP/HTTPS YouTube URLs are supported.")
        }

        val host = uri.host?.lowercase()
            ?: return YouTubeValidationResult.Invalid("URL does not contain a valid host.")
        if (host !in ALLOWED_HOSTS) {
            return YouTubeValidationResult.Invalid("Host '$host' is not a recognized YouTube domain.")
        }

        val pathSegments = (uri.path ?: "")
            .split('/')
            .filter { it.isNotBlank() }
        val queryParams = parseQuery(uri.rawQuery)

        val (videoId, kind) = when {
            host == "youtu.be" || host == "www.youtu.be" -> {
                val id = pathSegments.firstOrNull()
                id to YouTubeUrlKind.SHORT_LINK
            }
            pathSegments.firstOrNull() == "watch" -> {
                queryParams["v"] to YouTubeUrlKind.WATCH
            }
            pathSegments.firstOrNull() == "live" && pathSegments.size >= 2 -> {
                pathSegments[1] to YouTubeUrlKind.LIVE
            }
            pathSegments.firstOrNull() == "shorts" && pathSegments.size >= 2 -> {
                pathSegments[1] to YouTubeUrlKind.SHORTS
            }
            pathSegments.firstOrNull() == "embed" && pathSegments.size >= 2 -> {
                pathSegments[1] to YouTubeUrlKind.EMBED
            }
            else -> null to YouTubeUrlKind.WATCH
        }

        if (videoId == null || !VIDEO_ID_REGEX.matches(videoId)) {
            return YouTubeValidationResult.Invalid(
                "Could not extract a valid 11-character YouTube video ID."
            )
        }

        val startSeconds = parseTimestampParam(queryParams["t"] ?: queryParams["start"])
        val canonical = "https://www.youtube.com/watch?v=$videoId"
        return YouTubeValidationResult.Valid(
            videoId = videoId,
            canonicalUrl = canonical,
            urlKind = kind,
            startOffsetSeconds = startSeconds
        )
    }

    private fun parseQuery(rawQuery: String?): Map<String, String> {
        if (rawQuery.isNullOrBlank()) return emptyMap()
        return rawQuery.split('&')
            .mapNotNull { part ->
                val idx = part.indexOf('=')
                if (idx <= 0) null
                else part.substring(0, idx) to part.substring(idx + 1)
            }
            .toMap()
    }

    private fun parseTimestampParam(raw: String?): Long? {
        if (raw.isNullOrBlank()) return null
        val clean = raw.trim().lowercase()
        clean.toLongOrNull()?.let { return it.coerceAtLeast(0L) }
        val regex = Regex("^(?:(\\d+)h)?(?:(\\d+)m)?(?:(\\d+)s)?$")
        val match = regex.matchEntire(clean) ?: return null
        val hours = match.groupValues[1].toLongOrNull() ?: 0L
        val mins = match.groupValues[2].toLongOrNull() ?: 0L
        val secs = match.groupValues[3].toLongOrNull() ?: 0L
        val total = hours * 3600L + mins * 60L + secs
        return if (total > 0L) total else null
    }
}
