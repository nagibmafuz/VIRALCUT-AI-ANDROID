package com.viralcut.ai.feature.create

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.viralcut.ai.core.common.model.ProcessingEligibility
import com.viralcut.ai.core.common.model.VideoMetadata
import com.viralcut.ai.core.common.model.VideoProject
import com.viralcut.ai.core.common.util.YouTubeUrlValidator
import com.viralcut.ai.core.common.util.YouTubeValidationResult
import com.viralcut.ai.core.database.repository.ProjectRepository
import com.viralcut.ai.core.media.MediaSourceResolver
import com.viralcut.ai.core.network.YouTubeErrorKind
import com.viralcut.ai.core.network.YouTubeLookupResult
import com.viralcut.ai.core.network.YouTubeMetadataClient
import com.viralcut.ai.core.storage.UserPreferencesRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class CreateUiState(
    val isInspectingLocal: Boolean = false,
    val localMetadata: VideoMetadata? = null,
    val localError: String? = null,
    val youtubeInput: String = "",
    val youtubeValidation: YouTubeValidationResult? = null,
    val isFetchingYouTube: Boolean = false,
    val youtubeLookupResult: YouTubeLookupResult.Success? = null,
    val youtubeError: String? = null,
    val youtubeErrorKind: YouTubeErrorKind? = null,
    val persistedYouTubeProject: VideoProject? = null,
    val isSavingProject: Boolean = false,
    val statusBanner: String? = null
)

@HiltViewModel
class CreateViewModel @Inject constructor(
    private val mediaSourceResolver: MediaSourceResolver,
    private val youTubeMetadataClient: YouTubeMetadataClient,
    private val projectRepository: ProjectRepository,
    private val preferencesRepository: UserPreferencesRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(CreateUiState())
    val uiState: StateFlow<CreateUiState> = _uiState.asStateFlow()

    fun onYouTubeInputChanged(input: String) {
        val validation = if (input.isBlank()) null else YouTubeUrlValidator.validate(input)
        _uiState.update {
            it.copy(
                youtubeInput = input,
                youtubeValidation = validation,
                youtubeError = null,
                youtubeErrorKind = null,
                youtubeLookupResult = null,
                persistedYouTubeProject = null,
                statusBanner = null
            )
        }
    }

    fun fetchYouTubeMetadata() {
        val raw = _uiState.value.youtubeInput
        val validation = YouTubeUrlValidator.validate(raw)
        if (validation is YouTubeValidationResult.Invalid) {
            _uiState.update {
                it.copy(
                    youtubeValidation = validation,
                    youtubeError = validation.reason,
                    youtubeErrorKind = YouTubeErrorKind.INVALID_URL,
                    youtubeLookupResult = null,
                    persistedYouTubeProject = null
                )
            }
            return
        }

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    youtubeValidation = validation,
                    isFetchingYouTube = true,
                    youtubeError = null,
                    youtubeErrorKind = null,
                    youtubeLookupResult = null,
                    statusBanner = null
                )
            }
            val apiKey = preferencesRepository.getYouTubeDataApiKey()
            when (val result = youTubeMetadataClient.fetchMetadata(raw, optionalApiKey = apiKey)) {
                is YouTubeLookupResult.Success -> {
                    val prefs = preferencesRepository.preferences.first()
                    val existingProject = _uiState.value.persistedYouTubeProject
                    val persisted = if (existingProject != null &&
                        existingProject.youtubeVideoId == result.videoId
                    ) {
                        existingProject
                    } else {
                        projectRepository.createProjectFromMetadata(
                            metadata = result.metadata,
                            youtubeUrl = result.originalUrl,
                            youtubeVideoId = result.videoId,
                            defaultCaptionLanguage = prefs.defaultCaptionLanguage
                        )
                    }
                    _uiState.update {
                        it.copy(
                            isFetchingYouTube = false,
                            youtubeLookupResult = result,
                            youtubeError = null,
                            youtubeErrorKind = null,
                            persistedYouTubeProject = persisted,
                            statusBanner = "Project saved in My Projects. Import an authorized video file to enable clipping."
                        )
                    }
                }
                is YouTubeLookupResult.Failure -> {
                    _uiState.update {
                        it.copy(
                            isFetchingYouTube = false,
                            youtubeError = result.message,
                            youtubeErrorKind = result.errorKind
                        )
                    }
                }
            }
        }
    }

    fun clearLocalSelection() {
        _uiState.update {
            it.copy(
                isInspectingLocal = false,
                localMetadata = null,
                localError = null,
                statusBanner = null
            )
        }
    }

    fun inspectLocalVideo(uriString: String) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isInspectingLocal = true,
                    localError = null,
                    localMetadata = null,
                    statusBanner = null
                )
            }
            val result = mediaSourceResolver.inspectLocalUri(uriString)
            result.onSuccess { meta ->
                _uiState.update {
                    it.copy(
                        isInspectingLocal = false,
                        localMetadata = meta,
                        localError = if (meta.eligibility == ProcessingEligibility.ELIGIBLE) {
                            null
                        } else {
                            meta.eligibilityReason
                        }
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isInspectingLocal = false,
                        localError = err.message ?: "Failed to inspect selected video file."
                    )
                }
            }
        }
    }

    fun createProjectFromLocalVideo(onProjectCreated: (String) -> Unit) {
        val meta = _uiState.value.localMetadata ?: return
        if (meta.eligibility != ProcessingEligibility.ELIGIBLE) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSavingProject = true) }
            val prefs = preferencesRepository.preferences.first()
            val project = projectRepository.createProjectFromMetadata(
                metadata = meta,
                defaultCaptionLanguage = prefs.defaultCaptionLanguage
            )
            _uiState.update { it.copy(isSavingProject = false) }
            onProjectCreated(project.id)
        }
    }

    fun attachLocalVideoToYouTubeProject(uriString: String) {
        val existingProject = _uiState.value.persistedYouTubeProject
        val lookup = _uiState.value.youtubeLookupResult
        viewModelScope.launch {
            _uiState.update { it.copy(isInspectingLocal = true, youtubeError = null) }
            val inspected = mediaSourceResolver.inspectLocalUri(uriString)
            inspected.onSuccess { localMeta ->
                val prefs = preferencesRepository.preferences.first()
                val updatedProject = when {
                    existingProject != null -> {
                        projectRepository.attachLocalMediaToProject(existingProject.id, localMeta)
                            ?: existingProject
                    }
                    lookup != null -> {
                        val created = projectRepository.createProjectFromMetadata(
                            metadata = lookup.metadata,
                            youtubeUrl = lookup.originalUrl,
                            youtubeVideoId = lookup.videoId,
                            defaultCaptionLanguage = prefs.defaultCaptionLanguage
                        )
                        projectRepository.attachLocalMediaToProject(created.id, localMeta) ?: created
                    }
                    else -> {
                        projectRepository.createProjectFromMetadata(
                            metadata = localMeta,
                            defaultCaptionLanguage = prefs.defaultCaptionLanguage
                        )
                    }
                }
                _uiState.update {
                    it.copy(
                        isInspectingLocal = false,
                        persistedYouTubeProject = updatedProject,
                        statusBanner = if (updatedProject.eligibility == ProcessingEligibility.ELIGIBLE) {
                            "Authorized local video linked to '${updatedProject.name}'. Ready to continue."
                        } else {
                            updatedProject.eligibilityMessage
                        }
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isInspectingLocal = false,
                        youtubeError = err.message ?: "Could not inspect local video file.",
                        youtubeErrorKind = YouTubeErrorKind.SERVER_OR_PARSE_ERROR
                    )
                }
            }
        }
    }
}
