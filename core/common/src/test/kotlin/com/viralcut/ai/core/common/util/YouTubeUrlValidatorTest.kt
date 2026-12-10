package com.viralcut.ai.core.common.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class YouTubeUrlValidatorTest {

    @Test
    fun `validates standard watch url`() {
        val result = YouTubeUrlValidator.validate("https://www.youtube.com/watch?v=dQw4w9WgXcQ&t=95s")
        assertTrue(result is YouTubeValidationResult.Valid)
        val valid = result as YouTubeValidationResult.Valid
        assertEquals("dQw4w9WgXcQ", valid.videoId)
        assertEquals(YouTubeUrlKind.WATCH, valid.urlKind)
        assertEquals(95L, valid.startOffsetSeconds)
    }

    @Test
    fun `validates youtu be short link with h m s timestamp`() {
        val result = YouTubeUrlValidator.validate("youtu.be/abcDEF12345?t=1m30s")
        assertTrue(result is YouTubeValidationResult.Valid)
        val valid = result as YouTubeValidationResult.Valid
        assertEquals("abcDEF12345", valid.videoId)
        assertEquals(YouTubeUrlKind.SHORT_LINK, valid.urlKind)
        assertEquals(90L, valid.startOffsetSeconds)
    }

    @Test
    fun `validates youtube live and shorts urls`() {
        val live = YouTubeUrlValidator.validate("https://youtube.com/live/LiveId12345")
        assertTrue(live is YouTubeValidationResult.Valid)
        assertEquals(YouTubeUrlKind.LIVE, (live as YouTubeValidationResult.Valid).urlKind)

        val shorts = YouTubeUrlValidator.validate("https://m.youtube.com/shorts/Short123456")
        assertTrue(shorts is YouTubeValidationResult.Valid)
        assertEquals(YouTubeUrlKind.SHORTS, (shorts as YouTubeValidationResult.Valid).urlKind)
    }

    @Test
    fun `rejects non youtube domains and invalid video ids`() {
        val wrongHost = YouTubeUrlValidator.validate("https://notyoutube.com/watch?v=dQw4w9WgXcQ")
        assertTrue(wrongHost is YouTubeValidationResult.Invalid)

        val badId = YouTubeUrlValidator.validate("https://www.youtube.com/watch?v=short")
        assertTrue(badId is YouTubeValidationResult.Invalid)

        val blank = YouTubeUrlValidator.validate("   ")
        assertTrue(blank is YouTubeValidationResult.Invalid)
    }
}
