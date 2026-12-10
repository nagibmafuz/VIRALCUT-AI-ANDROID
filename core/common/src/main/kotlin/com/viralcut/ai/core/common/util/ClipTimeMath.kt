package com.viralcut.ai.core.common.util

data class TimeWindow(
    val startMs: Long,
    val endMs: Long
) {
    val durationMs: Long get() = endMs - startMs
}

object ClipTimeMath {
    const val MIN_CLIP_DURATION_MS: Long = 1_000L
    const val MAX_CLIP_DURATION_MS: Long = 180_000L

    fun validateSegment(
        startMs: Long,
        endMs: Long,
        sourceDurationMs: Long
    ): Boolean {
        if (sourceDurationMs < MIN_CLIP_DURATION_MS) return false
        if (startMs < 0L) return false
        if (endMs > sourceDurationMs) return false
        val duration = endMs - startMs
        return duration >= MIN_CLIP_DURATION_MS
    }

    fun clampSegment(
        startMs: Long,
        targetDurationMs: Long,
        sourceDurationMs: Long
    ): TimeWindow? {
        if (sourceDurationMs < MIN_CLIP_DURATION_MS) return null
        val boundedDuration = targetDurationMs
            .coerceIn(MIN_CLIP_DURATION_MS, minOf(MAX_CLIP_DURATION_MS, sourceDurationMs))
        val maxStart = (sourceDurationMs - boundedDuration).coerceAtLeast(0L)
        val clampedStart = startMs.coerceIn(0L, maxStart)
        val clampedEnd = (clampedStart + boundedDuration).coerceAtMost(sourceDurationMs)
        if (!validateSegment(clampedStart, clampedEnd, sourceDurationMs)) return null
        return TimeWindow(startMs = clampedStart, endMs = clampedEnd)
    }

    fun distributeUniformWindows(
        sourceDurationMs: Long,
        clipDurationMs: Long,
        requestedCount: Int
    ): List<TimeWindow> {
        if (requestedCount <= 0 || sourceDurationMs < MIN_CLIP_DURATION_MS) return emptyList()
        val effectiveDuration = clipDurationMs.coerceIn(
            MIN_CLIP_DURATION_MS,
            minOf(MAX_CLIP_DURATION_MS, sourceDurationMs)
        )
        val possibleCount = (sourceDurationMs / effectiveDuration).toInt().coerceAtLeast(1)
        val count = minOf(requestedCount, possibleCount)
        if (count == 1) {
            return listOfNotNull(clampSegment(0L, effectiveDuration, sourceDurationMs))
        }
        val slack = (sourceDurationMs - (count * effectiveDuration)).coerceAtLeast(0L)
        val gap = slack / count
        return (0 until count).mapNotNull { index ->
            val start = index * (effectiveDuration + gap)
            clampSegment(start, effectiveDuration, sourceDurationMs)
        }
    }
}
