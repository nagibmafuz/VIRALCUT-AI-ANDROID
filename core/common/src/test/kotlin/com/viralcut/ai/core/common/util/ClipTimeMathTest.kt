package com.viralcut.ai.core.common.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ClipTimeMathTest {

    @Test
    fun `validateSegment rejects out of range and tiny clips`() {
        assertTrue(ClipTimeMath.validateSegment(0L, 10_000L, 60_000L))
        assertFalse(ClipTimeMath.validateSegment(-1L, 10_000L, 60_000L))
        assertFalse(ClipTimeMath.validateSegment(0L, 65_000L, 60_000L))
        assertFalse(ClipTimeMath.validateSegment(5_000L, 5_500L, 60_000L))
    }

    @Test
    fun `clampSegment keeps clip inside source duration`() {
        val clamped = ClipTimeMath.clampSegment(startMs = 50_000L, targetDurationMs = 20_000L, sourceDurationMs = 60_000L)
        assertNotNull(clamped)
        assertEquals(40_000L, clamped!!.startMs)
        assertEquals(60_000L, clamped.endMs)
        assertEquals(20_000L, clamped.durationMs)
    }

    @Test
    fun `clampSegment returns null when source shorter than minimum`() {
        assertNull(ClipTimeMath.clampSegment(0L, 10_000L, 500L))
    }

    @Test
    fun `distributeUniformWindows generates non-overlapping valid segments`() {
        val windows = ClipTimeMath.distributeUniformWindows(
            sourceDurationMs = 120_000L,
            clipDurationMs = 20_000L,
            requestedCount = 3
        )
        assertEquals(3, windows.size)
        for (i in windows.indices) {
            assertTrue(ClipTimeMath.validateSegment(windows[i].startMs, windows[i].endMs, 120_000L))
            if (i > 0) {
                assertTrue(windows[i].startMs >= windows[i - 1].endMs)
            }
        }
    }
}
