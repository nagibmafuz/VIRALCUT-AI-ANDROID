package com.viralcut.ai.core.network

import com.viralcut.ai.core.common.model.ProcessingEligibility
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class YouTubeMetadataClientTest {

    private lateinit var server: MockWebServer
    private lateinit var client: YouTubeMetadataClient

    @Before
    fun setup() {
        server = MockWebServer()
        server.start()
        client = YouTubeMetadataClient(
            okHttpClient = OkHttpClient(),
            ioDispatcher = Dispatchers.Unconfined
        )
    }

    @After
    fun teardown() {
        server.shutdown()
    }

    @Test
    fun `fetchMetadata parses oEmbed and marks metadata only eligibility`() = runTest {
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody(
                    """
                    {
                      "title": "Sample Creator Video",
                      "author_name": "CreatorChannel",
                      "thumbnail_url": "https://i.ytimg.com/vi/dQw4w9WgXcQ/hqdefault.jpg",
                      "width": 1280,
                      "height": 720
                    }
                    """.trimIndent()
                )
        )

        val result = client.fetchMetadata(
            rawUrl = "https://youtu.be/dQw4w9WgXcQ?si=share",
            oEmbedBaseUrl = server.url("/oembed").toString()
        )
        assertTrue(result is YouTubeLookupResult.Success)
        val success = result as YouTubeLookupResult.Success
        assertEquals("Sample Creator Video", success.metadata.title)
        assertEquals("CreatorChannel", success.metadata.authorName)
        assertEquals("https://youtu.be/dQw4w9WgXcQ?si=share", success.originalUrl)
        assertEquals(ProcessingEligibility.METADATA_ONLY_NO_DIRECT_MEDIA, success.metadata.eligibility)
    }

    @Test
    fun `fetchMetadata classifies private or unavailable videos on 401 403 404`() = runTest {
        server.enqueue(MockResponse().setResponseCode(403))

        val result = client.fetchMetadata(
            rawUrl = "https://www.youtube.com/watch?v=dQw4w9WgXcQ",
            oEmbedBaseUrl = server.url("/oembed").toString()
        )
        assertTrue(result is YouTubeLookupResult.Failure)
        val failure = result as YouTubeLookupResult.Failure
        assertEquals(YouTubeErrorKind.UNAVAILABLE_OR_PRIVATE, failure.errorKind)
        assertEquals(403, failure.httpCode)
    }

    @Test
    fun `fetchMetadata classifies network failure when server unreachable`() = runTest {
        val closedUrl = server.url("/oembed").toString()
        server.shutdown()

        val result = client.fetchMetadata(
            rawUrl = "https://www.youtube.com/watch?v=dQw4w9WgXcQ",
            oEmbedBaseUrl = closedUrl
        )
        assertTrue(result is YouTubeLookupResult.Failure)
        val failure = result as YouTubeLookupResult.Failure
        assertEquals(YouTubeErrorKind.NETWORK_ERROR, failure.errorKind)
        assertTrue(failure.isNetworkError)
    }

    @Test
    fun `fetchMetadata rejects invalid url before network call`() = runTest {
        val result = client.fetchMetadata(
            rawUrl = "https://example.com/video.mp4",
            oEmbedBaseUrl = server.url("/oembed").toString()
        )
        assertTrue(result is YouTubeLookupResult.Failure)
        assertEquals(YouTubeErrorKind.INVALID_URL, (result as YouTubeLookupResult.Failure).errorKind)
    }

    @Test
    fun `parseIso8601DurationMs parses hours minutes seconds`() {
        assertEquals(754_000L, YouTubeMetadataClient.parseIso8601DurationMs("PT12M34S"))
        assertEquals(3_661_000L, YouTubeMetadataClient.parseIso8601DurationMs("PT1H1M1S"))
    }
}
