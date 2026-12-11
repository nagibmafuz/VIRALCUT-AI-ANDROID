package com.viralcut.ai.core.designsystem.component

import android.content.Context
import androidx.media3.common.PlaybackException
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class VideoPreviewDiagnosticsTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun `validateUriFormat accepts content file https and rejects blank or unsupported schemes`() {
        assertTrue(VideoPreviewDiagnostics.validateUriFormat("content://media/external/video/media/1") is VideoPreviewUriCheck.Valid)
        assertTrue(VideoPreviewDiagnostics.validateUriFormat("file:///storage/emulated/0/clip.mp4") is VideoPreviewUriCheck.Valid)
        assertTrue(VideoPreviewDiagnostics.validateUriFormat(null) is VideoPreviewUriCheck.Invalid)
        assertTrue(VideoPreviewDiagnostics.validateUriFormat("   ") is VideoPreviewUriCheck.Invalid)
        assertTrue(VideoPreviewDiagnostics.validateUriFormat("ftp://example.com/video.mp4") is VideoPreviewUriCheck.Invalid)
        assertTrue(VideoPreviewDiagnostics.validateUriFormat("file://") is VideoPreviewUriCheck.Invalid)
    }

    @Test
    fun `isSourceReachable detects missing vs existing local file`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val existing = tempFolder.newFile("sample.mp4")
        assertTrue(VideoPreviewDiagnostics.isSourceReachable(context, existing.toURI().toString()))
        assertFalse(VideoPreviewDiagnostics.isSourceReachable(context, "file:///nonexistent/missing_clip.mp4"))
    }

    @Test
    fun `classifyPlaybackError explains missing file permission container and decoder errors`() {
        val notFound = VideoPreviewDiagnostics.classifyPlaybackError(
            PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND,
            null
        )
        assertTrue(notFound.contains("not be found", ignoreCase = true))

        val permission = VideoPreviewDiagnostics.classifyPlaybackError(
            PlaybackException.ERROR_CODE_IO_NO_PERMISSION,
            null
        )
        assertTrue(permission.contains("permission", ignoreCase = true))

        val container = VideoPreviewDiagnostics.classifyPlaybackError(
            PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED,
            null
        )
        assertTrue(container.contains("unsupported", ignoreCase = true))

        val decoder = VideoPreviewDiagnostics.classifyPlaybackError(
            PlaybackException.ERROR_CODE_DECODER_INIT_FAILED,
            "OMX.h265 failed"
        )
        assertTrue(decoder.contains("decoder", ignoreCase = true))
    }
}
