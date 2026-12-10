package com.viralcut.ai.core.common.util

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

object TimeAndFormatters {

    fun formatDurationMs(durationMs: Long?): String {
        if (durationMs == null || durationMs < 0L) return "Unknown"
        val totalSeconds = durationMs / 1000L
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return if (hours > 0L) {
            String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%02d:%02d", minutes, seconds)
        }
    }

    fun formatBytes(bytes: Long?): String {
        if (bytes == null || bytes < 0L) return "Unknown"
        if (bytes < 1024L) return "$bytes B"
        val kb = bytes / 1024.0
        if (kb < 1024.0) return String.format(Locale.US, "%.1f KB", kb)
        val mb = kb / 1024.0
        if (mb < 1024.0) return String.format(Locale.US, "%.1f MB", mb)
        val gb = mb / 1024.0
        return String.format(Locale.US, "%.2f GB", gb)
    }

    fun formatResolution(width: Int?, height: Int?): String {
        if (width == null || height == null || width <= 0 || height <= 0) return "Unknown"
        return "${width}×${height}"
    }

    fun formatFrameRate(fps: Float?): String {
        if (fps == null || fps <= 0f) return "Unknown"
        val rounded = (fps * 10f).roundToInt() / 10f
        return if (rounded % 1f == 0f) "${rounded.toInt()} fps" else "$rounded fps"
    }

    fun formatTimestampDate(epochMs: Long): String {
        val formatter = SimpleDateFormat("MMM d, yyyy • HH:mm", Locale.getDefault())
        return formatter.format(Date(epochMs))
    }
}
