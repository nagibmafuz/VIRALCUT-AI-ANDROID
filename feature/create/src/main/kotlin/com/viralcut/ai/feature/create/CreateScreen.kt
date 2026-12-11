package com.viralcut.ai.feature.create

import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Error
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.viralcut.ai.core.common.model.ProcessingEligibility
import com.viralcut.ai.core.common.util.TimeAndFormatters
import com.viralcut.ai.core.common.util.YouTubeValidationResult
import com.viralcut.ai.core.designsystem.component.SectionHeader
import com.viralcut.ai.core.designsystem.component.StatusBadge
import com.viralcut.ai.core.designsystem.component.VideoPreviewPlayer
import com.viralcut.ai.core.designsystem.component.ViralCutCard
import com.viralcut.ai.core.designsystem.theme.ViralCutColors
import com.viralcut.ai.core.network.YouTubeErrorKind

@Composable
fun CreateClipsRoute(
    onOpenYouTubeInput: () -> Unit,
    onProjectCreated: (String) -> Unit,
    viewModel: CreateViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    val openDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            viewModel.inspectLocalVideo(uri.toString())
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.inspectLocalVideo(uri.toString())
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            SectionHeader(
                title = "Create Clips",
                subtitle = "Import a local video file or inspect a YouTube link"
            )
        }

        item {
            ViralCutCard(borderColor = ViralCutColors.ElectricViolet.copy(alpha = 0.55f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Rounded.UploadFile,
                        contentDescription = null,
                        tint = ViralCutColors.SoftLilac
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "Local Video Import",
                            style = MaterialTheme.typography.titleMedium,
                            color = ViralCutColors.TextPrimary
                        )
                        Text(
                            text = "MP4, MOV, MKV and device-supported decoders via safe URI access",
                            style = MaterialTheme.typography.bodyMedium,
                            color = ViralCutColors.TextSecondary
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = {
                            openDocumentLauncher.launch(
                                arrayOf(
                                    "video/mp4",
                                    "video/quicktime",
                                    "video/x-matroska",
                                    "video/*"
                                )
                            )
                        },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ViralCutColors.ElectricViolet
                        )
                    ) {
                        Text("Files (SAF)")
                    }

                    FilledTonalButton(
                        onClick = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(
                                    ActivityResultContracts.PickVisualMedia.VideoOnly
                                )
                            )
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Photo Picker")
                    }
                }
            }
        }

        item {
            ViralCutCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Rounded.Link,
                        contentDescription = null,
                        tint = ViralCutColors.CyanAccent
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "YouTube URL Input",
                            style = MaterialTheme.typography.titleMedium,
                            color = ViralCutColors.TextPrimary
                        )
                        Text(
                            text = "Validate URL, extract Video ID, inspect official metadata & link media",
                            style = MaterialTheme.typography.bodyMedium,
                            color = ViralCutColors.TextSecondary
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedButton(
                    onClick = onOpenYouTubeInput,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Open YouTube URL Screen")
                }
            }
        }

        if (state.isInspectingLocal) {
            item {
                ViralCutCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(modifier = Modifier.size(22.dp))
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = "Reading video metadata without copying source file...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = ViralCutColors.TextPrimary
                        )
                    }
                }
            }
        }

        state.localError?.let { error ->
            item {
                ViralCutCard(borderColor = ViralCutColors.ErrorRed) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Rounded.Error,
                            contentDescription = null,
                            tint = ViralCutColors.ErrorRed
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = error,
                            style = MaterialTheme.typography.bodyMedium,
                            color = ViralCutColors.TextPrimary
                        )
                    }
                }
            }
        }

        state.localMetadata?.let { meta ->
            item {
                ViralCutCard(borderColor = ViralCutColors.SuccessGreen.copy(alpha = 0.6f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Inspected Video",
                            style = MaterialTheme.typography.titleMedium,
                            color = ViralCutColors.TextPrimary
                        )
                        StatusBadge(
                            label = if (meta.eligibility == ProcessingEligibility.ELIGIBLE) {
                                "Ready"
                            } else {
                                "Unsupported"
                            },
                            accentColor = if (meta.eligibility == ProcessingEligibility.ELIGIBLE) {
                                ViralCutColors.SuccessGreen
                            } else {
                                ViralCutColors.ErrorRed
                            }
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    if (meta.eligibility == ProcessingEligibility.ELIGIBLE && !meta.sourceUri.isNullOrBlank()) {
                        VideoPreviewPlayer(
                            videoUri = meta.sourceUri,
                            fallbackDurationMs = meta.durationMs
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                    } else if (meta.thumbnailUri != null) {
                        AsyncImage(
                            model = meta.thumbnailUri,
                            contentDescription = "Video thumbnail",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(16f / 9f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(ViralCutColors.ElevatedSurface)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                    }

                    MetadataLine("File", meta.title)
                    MetadataLine("Duration", TimeAndFormatters.formatDurationMs(meta.durationMs))
                    MetadataLine(
                        "Resolution",
                        TimeAndFormatters.formatResolution(meta.width, meta.height)
                    )
                    MetadataLine("Frame Rate", TimeAndFormatters.formatFrameRate(meta.frameRate))
                    MetadataLine("File Size", TimeAndFormatters.formatBytes(meta.fileSizeBytes))
                    MetadataLine("Format", meta.mimeType ?: "Unknown")

                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = meta.eligibilityReason,
                        style = MaterialTheme.typography.bodyMedium,
                        color = ViralCutColors.TextSecondary
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    Button(
                        onClick = { viewModel.createProjectFromLocalVideo(onProjectCreated) },
                        enabled = meta.eligibility == ProcessingEligibility.ELIGIBLE &&
                            !state.isSavingProject,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ViralCutColors.ElectricViolet
                        )
                    ) {
                        if (state.isSavingProject) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        } else {
                            Icon(Icons.Rounded.Movie, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Continue to Editor")
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                openDocumentLauncher.launch(
                                    arrayOf(
                                        "video/mp4",
                                        "video/quicktime",
                                        "video/x-matroska",
                                        "video/*"
                                    )
                                )
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Select Another Video")
                        }
                        OutlinedButton(
                            onClick = { viewModel.clearLocalSelection() },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Cancel")
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun YouTubeInputRoute(
    onBack: () -> Unit,
    onProjectSaved: (String) -> Unit,
    viewModel: CreateViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    val attachLocalLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            viewModel.attachLocalVideoToYouTubeProject(uri.toString())
        }
    }

    Scaffold(
        containerColor = ViralCutColors.DeepNavy,
        topBar = {
            TopAppBar(
                title = { Text("YouTube URL Import") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = ViralCutColors.DeepNavy,
                    titleContentColor = ViralCutColors.TextPrimary,
                    navigationIconContentColor = ViralCutColors.TextPrimary
                )
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                ViralCutCard {
                    Text(
                        text = "Paste a supported YouTube URL",
                        style = MaterialTheme.typography.titleMedium,
                        color = ViralCutColors.TextPrimary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Supports youtube.com/watch, youtu.be, youtube.com/shorts, and youtube.com/live links.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = ViralCutColors.TextSecondary
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    OutlinedTextField(
                        value = state.youtubeInput,
                        onValueChange = viewModel::onYouTubeInputChanged,
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("YouTube Video URL") },
                        placeholder = { Text("https://www.youtube.com/watch?v=...") },
                        singleLine = true,
                        trailingIcon = {
                            if (state.youtubeInput.isNotEmpty()) {
                                IconButton(onClick = { viewModel.onYouTubeInputChanged("") }) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Clear")
                                }
                            }
                        }
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE)
                                    as? ClipboardManager
                                val clipText = clipboard?.primaryClip
                                    ?.takeIf { it.itemCount > 0 }
                                    ?.getItemAt(0)
                                    ?.coerceToText(context)
                                    ?.toString()
                                if (!clipText.isNullOrBlank()) {
                                    viewModel.onYouTubeInputChanged(clipText)
                                }
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                Icons.Rounded.ContentCopy,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Paste")
                        }

                        Button(
                            onClick = { viewModel.fetchYouTubeMetadata() },
                            enabled = !state.isFetchingYouTube && state.youtubeInput.isNotBlank(),
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ViralCutColors.ElectricViolet
                            )
                        ) {
                            if (state.isFetchingYouTube) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Loading...")
                            } else {
                                Text("Validate")
                            }
                        }
                    }

                    state.youtubeValidation?.let { validation ->
                        Spacer(modifier = Modifier.height(12.dp))
                        when (validation) {
                            is YouTubeValidationResult.Valid -> {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        Icons.Rounded.CheckCircle,
                                        contentDescription = null,
                                        tint = ViralCutColors.SuccessGreen,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Valid ${validation.urlKind.name.lowercase()} URL • ID: ${validation.videoId}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = ViralCutColors.SuccessGreen
                                    )
                                }
                            }
                            is YouTubeValidationResult.Invalid -> {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        Icons.Rounded.Error,
                                        contentDescription = null,
                                        tint = ViralCutColors.ErrorRed,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = validation.reason,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = ViralCutColors.ErrorRed
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (state.isFetchingYouTube) {
                item {
                    ViralCutCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = "Fetching official YouTube oEmbed metadata...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = ViralCutColors.TextPrimary
                            )
                        }
                    }
                }
            }

            state.youtubeError?.let { error ->
                item {
                    val errorTitle = when (state.youtubeErrorKind) {
                        YouTubeErrorKind.INVALID_URL -> "Invalid YouTube URL"
                        YouTubeErrorKind.UNAVAILABLE_OR_PRIVATE -> "Private or Unavailable Video"
                        YouTubeErrorKind.NETWORK_ERROR -> "Network Connection Error"
                        YouTubeErrorKind.SERVER_OR_PARSE_ERROR, null -> "Metadata Lookup Failed"
                    }
                    val errorIcon = when (state.youtubeErrorKind) {
                        YouTubeErrorKind.UNAVAILABLE_OR_PRIVATE -> Icons.Rounded.Lock
                        YouTubeErrorKind.NETWORK_ERROR -> Icons.Rounded.WifiOff
                        else -> Icons.Rounded.Error
                    }
                    ViralCutCard(borderColor = ViralCutColors.ErrorRed) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = errorIcon,
                                contentDescription = null,
                                tint = ViralCutColors.ErrorRed
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = errorTitle,
                                style = MaterialTheme.typography.titleMedium,
                                color = ViralCutColors.ErrorRed
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = error,
                            style = MaterialTheme.typography.bodyMedium,
                            color = ViralCutColors.TextPrimary
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = { viewModel.fetchYouTubeMetadata() },
                            enabled = !state.isFetchingYouTube && state.youtubeInput.isNotBlank()
                        ) {
                            Icon(
                                Icons.Rounded.Refresh,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Retry")
                        }
                    }
                }
            }

            state.youtubeLookupResult?.let { result ->
                item {
                    val meta = result.metadata
                    val project = state.persistedYouTubeProject
                    val hasLinkedMedia = project?.eligibility == ProcessingEligibility.ELIGIBLE &&
                        !project.sourceUri.isNullOrBlank()

                    ViralCutCard(
                        borderColor = if (hasLinkedMedia) {
                            ViralCutColors.SuccessGreen.copy(alpha = 0.7f)
                        } else {
                            ViralCutColors.WarningAmber.copy(alpha = 0.7f)
                        }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Video Information",
                                style = MaterialTheme.typography.titleMedium,
                                color = ViralCutColors.TextPrimary
                            )
                            StatusBadge(
                                label = if (hasLinkedMedia) "Media Linked" else "Media Required",
                                accentColor = if (hasLinkedMedia) {
                                    ViralCutColors.SuccessGreen
                                } else {
                                    ViralCutColors.WarningAmber
                                }
                            )
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        if (meta.thumbnailUri != null) {
                            AsyncImage(
                                model = meta.thumbnailUri,
                                contentDescription = "YouTube video thumbnail",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(16f / 9f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(ViralCutColors.ElevatedSurface)
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                        }

                        MetadataLine("Title", meta.title)
                        MetadataLine("Creator", meta.authorName ?: "Unknown")
                        MetadataLine("Video ID", result.videoId)
                        MetadataLine(
                            "Source Status",
                            if (hasLinkedMedia) {
                                "Authorized local video linked — ready for editing"
                            } else {
                                "Video information loaded — media file required"
                            }
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    (if (hasLinkedMedia) ViralCutColors.SuccessGreen else ViralCutColors.WarningAmber)
                                        .copy(alpha = 0.12f)
                                )
                                .padding(12.dp)
                        ) {
                            Row(verticalAlignment = Alignment.Top) {
                                Icon(
                                    imageVector = if (hasLinkedMedia) {
                                        Icons.Rounded.CheckCircle
                                    } else {
                                        Icons.Rounded.Warning
                                    },
                                    contentDescription = null,
                                    tint = if (hasLinkedMedia) {
                                        ViralCutColors.SuccessGreen
                                    } else {
                                        ViralCutColors.WarningAmber
                                    },
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = state.statusBanner ?: meta.eligibilityReason,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = ViralCutColors.TextPrimary
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        Button(
                            onClick = {
                                attachLocalLauncher.launch(
                                    arrayOf(
                                        "video/mp4",
                                        "video/quicktime",
                                        "video/x-matroska",
                                        "video/*"
                                    )
                                )
                            },
                            enabled = !state.isInspectingLocal,
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ViralCutColors.ElectricViolet
                            )
                        ) {
                            Icon(Icons.Rounded.UploadFile, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                if (hasLinkedMedia) {
                                    "Replace Linked Authorized Video"
                                } else {
                                    "Import Video"
                                }
                            )
                        }

                        if (project != null) {
                            Spacer(modifier = Modifier.height(8.dp))
                            OutlinedButton(
                                onClick = { onProjectSaved(project.id) },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Continue to Project")
                                Spacer(modifier = Modifier.width(8.dp))
                                Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MetadataLine(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = ViralCutColors.TextSecondary
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = ViralCutColors.TextPrimary
        )
    }
}
