package com.viralcut.ai.core.designsystem.component

import android.content.Context
import android.net.Uri
import android.view.ViewGroup
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.viralcut.ai.core.common.util.TimeAndFormatters
import com.viralcut.ai.core.designsystem.theme.ViralCutColors
import kotlinx.coroutines.delay
import java.io.File

sealed class VideoPreviewUriCheck {
    data class Valid(val uriString: String) : VideoPreviewUriCheck()
    data class Invalid(val reason: String) : VideoPreviewUriCheck()
}

object VideoPreviewDiagnostics {
    private val ALLOWED_SCHEMES = setOf("content", "file", "https", "http")

    fun validateUriFormat(uriString: String?): VideoPreviewUriCheck {
        if (uriString.isNullOrBlank()) {
            return VideoPreviewUriCheck.Invalid("No video source URI is attached.")
        }
        val parsed = runCatching { java.net.URI(uriString.trim()) }.getOrNull()
            ?: return VideoPreviewUriCheck.Invalid("The video URI format is invalid.")
        val scheme = parsed.scheme?.lowercase()
        if (scheme !in ALLOWED_SCHEMES) {
            return VideoPreviewUriCheck.Invalid(
                "Unsupported video URI scheme '${scheme ?: "none"}'."
            )
        }
        if (scheme == "file" && parsed.path.isNullOrBlank()) {
            return VideoPreviewUriCheck.Invalid("File URI does not point to a valid path.")
        }
        return VideoPreviewUriCheck.Valid(uriString.trim())
    }

    fun isSourceReachable(context: Context?, uriString: String): Boolean {
        val parsed = runCatching { java.net.URI(uriString) }.getOrNull() ?: return false
        return when (parsed.scheme?.lowercase()) {
            "file" -> runCatching { File(parsed.path).exists() }.getOrDefault(false)
            "content" -> runCatching {
                val androidUri = Uri.parse(uriString)
                context?.contentResolver?.openAssetFileDescriptor(androidUri, "r")?.use { true } ?: false
            }.getOrDefault(false)
            "http", "https" -> true
            else -> false
        }
    }

    fun classifyPlaybackError(errorCode: Int, rawMessage: String?): String {
        return when (errorCode) {
            PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND ->
                "Video source file could not be found. It may have been moved or deleted."
            PlaybackException.ERROR_CODE_IO_NO_PERMISSION ->
                "Read permission for this video expired or was denied. Re-select the video."
            PlaybackException.ERROR_CODE_IO_UNSPECIFIED,
            PlaybackException.ERROR_CODE_IO_READ_POSITION_OUT_OF_RANGE ->
                "Unable to read from the selected video source."
            PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED,
            PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED,
            PlaybackException.ERROR_CODE_PARSING_MANIFEST_MALFORMED,
            PlaybackException.ERROR_CODE_PARSING_MANIFEST_UNSUPPORTED ->
                "Unsupported or corrupted video container format."
            PlaybackException.ERROR_CODE_DECODER_INIT_FAILED,
            PlaybackException.ERROR_CODE_DECODER_QUERY_FAILED,
            PlaybackException.ERROR_CODE_DECODING_FAILED,
            PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED,
            PlaybackException.ERROR_CODE_DECODING_FORMAT_EXCEEDS_CAPABILITIES ->
                "Device video decoder could not decode this stream (${rawMessage ?: "unsupported codec"})."
            else -> rawMessage?.takeIf { it.isNotBlank() }
                ?: "Video playback failed (error code $errorCode)."
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
fun VideoPreviewPlayer(
    videoUri: String?,
    modifier: Modifier = Modifier,
    fallbackDurationMs: Long? = null
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var playerError by remember(videoUri) { mutableStateOf<String?>(null) }
    var isBuffering by remember(videoUri) { mutableStateOf(true) }
    var isPlaying by remember(videoUri) { mutableStateOf(false) }
    var isEnded by remember(videoUri) { mutableStateOf(false) }
    var durationMs by remember(videoUri) { mutableLongStateOf(fallbackDurationMs ?: 0L) }
    var positionMs by remember(videoUri) { mutableLongStateOf(0L) }
    var isScrubbing by remember(videoUri) { mutableStateOf(false) }
    var scrubFraction by remember(videoUri) { mutableFloatStateOf(0f) }

    val uriCheck = remember(videoUri) { VideoPreviewDiagnostics.validateUriFormat(videoUri) }

    val exoPlayer = remember(videoUri) {
        if (uriCheck is VideoPreviewUriCheck.Invalid) {
            playerError = uriCheck.reason
            isBuffering = false
            null
        } else {
            val validUri = (uriCheck as VideoPreviewUriCheck.Valid).uriString
            if (!VideoPreviewDiagnostics.isSourceReachable(context, validUri)) {
                playerError = "Source video file is missing or permission expired. Select or re-link the file."
                isBuffering = false
                null
            } else {
                runCatching {
                    ExoPlayer.Builder(context).build().apply {
                        setMediaItem(MediaItem.fromUri(Uri.parse(validUri)))
                        prepare()
                        playWhenReady = false
                    }
                }.getOrElse { err ->
                    playerError = "Player initialization failed: ${err.message ?: "unknown error"}"
                    isBuffering = false
                    null
                }
            }
        }
    }

    DisposableEffect(exoPlayer, lifecycleOwner) {
        if (exoPlayer == null) {
            onDispose { }
        } else {
            val listener = object : Player.Listener {
                override fun onIsPlayingChanged(playing: Boolean) {
                    isPlaying = playing
                }

                override fun onPlaybackStateChanged(playbackState: Int) {
                    isBuffering = playbackState == Player.STATE_BUFFERING
                    isEnded = playbackState == Player.STATE_ENDED
                    if (playbackState == Player.STATE_READY) {
                        val realDuration = exoPlayer.duration
                        if (realDuration > 0L) {
                            durationMs = realDuration
                        }
                    }
                }

                override fun onPlayerError(error: PlaybackException) {
                    isBuffering = false
                    isPlaying = false
                    playerError = VideoPreviewDiagnostics.classifyPlaybackError(
                        error.errorCode,
                        error.message
                    )
                }
            }

            val lifecycleObserver = LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_PAUSE || event == Lifecycle.Event.ON_STOP) {
                    exoPlayer.pause()
                }
            }

            exoPlayer.addListener(listener)
            lifecycleOwner.lifecycle.addObserver(lifecycleObserver)

            onDispose {
                lifecycleOwner.lifecycle.removeObserver(lifecycleObserver)
                exoPlayer.removeListener(listener)
                exoPlayer.release()
            }
        }
    }

    LaunchedEffect(exoPlayer, isPlaying, isScrubbing) {
        while (exoPlayer != null && isPlaying && !isScrubbing) {
            positionMs = exoPlayer.currentPosition.coerceAtLeast(0L)
            val dur = exoPlayer.duration
            if (dur > 0L) durationMs = dur
            delay(200L)
        }
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(12.dp))
                .background(ViralCutColors.ElevatedSurface),
            contentAlignment = Alignment.Center
        ) {
            if (playerError != null) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ErrorOutline,
                        contentDescription = null,
                        tint = ViralCutColors.ErrorRed,
                        modifier = Modifier.size(32.dp)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = playerError.orEmpty(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = ViralCutColors.TextPrimary
                    )
                }
            } else if (exoPlayer != null) {
                AndroidView(
                    factory = { ctx ->
                        PlayerView(ctx).apply {
                            useController = false
                            resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                            layoutParams = ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                            player = exoPlayer
                        }
                    },
                    update = { view ->
                        if (view.player !== exoPlayer) {
                            view.player = exoPlayer
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )

                if (isBuffering) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(32.dp),
                        color = ViralCutColors.ElectricPurple
                    )
                }
            }
        }

        if (exoPlayer != null && playerError == null) {
            Spacer(modifier = Modifier.height(8.dp))

            val safeDuration = durationMs.coerceAtLeast(1L)
            val sliderValue = if (isScrubbing) {
                scrubFraction
            } else {
                (positionMs.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilledIconButton(
                    onClick = {
                        if (isEnded) {
                            exoPlayer.seekTo(0L)
                            exoPlayer.play()
                        } else if (isPlaying) {
                            exoPlayer.pause()
                        } else {
                            exoPlayer.play()
                        }
                    },
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = ViralCutColors.ElectricViolet,
                        contentColor = ViralCutColors.TextPrimary
                    ),
                    modifier = Modifier.size(38.dp)
                ) {
                    Icon(
                        imageVector = when {
                            isEnded -> Icons.Rounded.Replay
                            isPlaying -> Icons.Rounded.Pause
                            else -> Icons.Rounded.PlayArrow
                        },
                        contentDescription = if (isPlaying) "Pause" else "Play"
                    )
                }

                Slider(
                    value = sliderValue,
                    onValueChange = { fraction ->
                        isScrubbing = true
                        scrubFraction = fraction.coerceIn(0f, 1f)
                        positionMs = (scrubFraction * safeDuration).toLong()
                    },
                    onValueChangeFinished = {
                        val targetMs = (scrubFraction * safeDuration).toLong()
                        exoPlayer.seekTo(targetMs)
                        positionMs = targetMs
                        isScrubbing = false
                    },
                    colors = SliderDefaults.colors(
                        thumbColor = ViralCutColors.ElectricPurple,
                        activeTrackColor = ViralCutColors.ElectricPurple,
                        inactiveTrackColor = ViralCutColors.CardBorder
                    ),
                    modifier = Modifier.weight(1f)
                )

                Spacer(modifier = Modifier.width(2.dp))
                Text(
                    text = "${TimeAndFormatters.formatDurationMs(positionMs)} / " +
                        TimeAndFormatters.formatDurationMs(durationMs.takeIf { it > 0L }),
                    style = MaterialTheme.typography.labelMedium,
                    color = ViralCutColors.TextSecondary
                )
            }
        }
    }
}
