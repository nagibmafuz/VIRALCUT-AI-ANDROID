package com.viralcut.ai.core.common.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class YouTubeUrlValidatorTest {

    @Test
    fun `validates standard watch url with extra query params`() {
        val result = YouTubeUrlValidator.validate(
            "https://www.youtube.com/watch?app=desktop&v=dQw4w9WgXcQ&t=95s&si=share123"
        )
        assertTrue(result is YouTubeValidationResult.Valid)
        val valid = result as YouTubeValidationResult.Valid
        assertEquals("dQw4w9WgXcQ", valid.videoId)
        assertEquals(YouTubeUrlKind.WATCH, valid.urlKind)
        assertEquals(95L, valid.startOffsetSeconds)
        assertEquals("https://www.youtube.com/watch?v=dQw4w9WgXcQ", valid.canonicalUrl)
    }

    @Test
    fun `validates youtu be short link with extra params and h m s timestamp`() {
        val result = YouTubeUrlValidator.validate("https://youtu.be/abcDEF12345?si=xyz&t=1m30s")
        assertTrue(result is YouTubeValidationResult.Valid)
        val valid = result as YouTubeValidationResult.Valid
        assertEquals("abcDEF12345", valid.videoId)
        assertEquals(YouTubeUrlKind.SHORT_LINK, valid.urlKind)
        assertEquals(90L, valid.startOffsetSeconds)
    }

    @Test
    fun `validates youtube shorts and live urls`() {
        val shorts = YouTubeUrlValidator.validate("https://youtube.com/shorts/Short123456?feature=share")
        assertTrue(shorts is YouTubeValidationResult.Valid)
        assertEquals(YouTubeUrlKind.SHORTS, (shorts as YouTubeValidationResult.Valid).urlKind)
        assertEquals("Short123456", shorts.videoId)

        val live = YouTubeUrlValidator.validate("https://www.youtube.com/live/LiveId12345?si=abc")
        assertTrue(live is YouTubeValidationResult.Valid)
        assertEquals(YouTubeUrlKind.LIVE, (live as YouTubeValidationResult.Valid).urlKind)
        assertEquals("LiveId12345", live.videoId)
    }

    @Test
    fun `handles url-encoded query values and rejects malformed percent encoding safely`() {
        val encoded = YouTubeUrlValidator.validate(
            "https://www.youtube.com/watch?v=dQw4w9WgXcQ&t=1m5s&title=My%20Video"
        )
        assertTrue(encoded is YouTubeValidationResult.Valid)
        assertEquals(65L, (encoded as YouTubeValidationResult.Valid).startOffsetSeconds)

        val malformed = YouTubeUrlValidator.validate(
            "https://www.youtube.com/watch?v=%ZZinvalid"
        )
        assertTrue(malformed is YouTubeValidationResult.Invalid)
    }

    @Test
    fun `rejects empty malformed and unrelated urls without crashing`() {
        assertTrue(YouTubeUrlValidator.validate("") is YouTubeValidationResult.Invalid)
        assertTrue(YouTubeUrlValidator.validate("   \n  ") is YouTubeValidationResult.Invalid)
        assertTrue(YouTubeUrlValidator.validate("not a valid url at all") is YouTubeValidationResult.Invalid)
        assertTrue(
            YouTubeUrlValidator.validate("https://vimeo.com/123456789") is YouTubeValidationResult.Invalid
        )
        assertTrue(
            YouTubeUrlValidator.validate("https://notyoutube.com/watch?v=dQw4w9WgXcQ") is YouTubeValidationResult.Invalid
        )
        assertTrue(
            YouTubeUrlValidator.validate("https://www.youtube.com/watch?v=short") is YouTubeValidationResult.Invalid
        )
    }
}
