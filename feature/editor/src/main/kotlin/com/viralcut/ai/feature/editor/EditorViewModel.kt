package com.viralcut.ai.feature.editor

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.viralcut.ai.core.common.model.CaptionLanguage
import com.viralcut.ai.core.common.model.CaptionPreset
import com.viralcut.ai.core.common.model.LayoutPreset
import com.viralcut.ai.core.common.model.MediaSourceType
import com.viralcut.ai.core.common.model.VideoProject
import com.viralcut.ai.core.database.repository.ProjectRepository
import com.viralcut.ai.core.media.MediaSourceResolver
import com.viralcut.ai.core.storage.StorageManager
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class EditorUiState(
    val project: VideoProject? = null,
    val isSourceAccessible: Boolean = false,
    val statusMessage: String? = null
)

@HiltViewModel
class EditorViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val projectRepository: ProjectRepository,
    private val mediaSourceResolver: MediaSourceResolver,
    private val storageManager: StorageManager
) : ViewModel() {

    private val projectId: String = checkNotNull(savedStateHandle["projectId"])
    private val statusMsg = MutableStateFlow<String?>(null)

    val uiState: StateFlow<EditorUiState> = combine(
        projectRepository.observeProject(projectId),
        statusMsg
    ) { project, msg ->
        val accessible = if (project?.sourceType == MediaSourceType.LOCAL_FILE) {
            storageManager.isUriAccessible(project.sourceUri)
        } else {
            false
        }
        EditorUiState(
            project = project,
            isSourceAccessible = accessible,
            statusMessage = msg
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = EditorUiState()
    )

    fun relinkLocalVideo(uriString: String) {
        viewModelScope.launch {
            val inspected = mediaSourceResolver.inspectLocalUri(uriString)
            inspected.onSuccess { metadata ->
                projectRepository.attachLocalMediaToProject(projectId, metadata)
                statusMsg.value = "Local video linked and metadata verified."
            }.onFailure { err ->
                statusMsg.value = err.message ?: "Failed to link local video."
            }
        }
    }

    fun updateSettings(
        layoutPreset: LayoutPreset,
        captionPreset: CaptionPreset,
        captionLanguage: CaptionLanguage
    ) {
        viewModelScope.launch {
            projectRepository.updateEditorSettings(
                projectId = projectId,
                layoutPreset = layoutPreset,
                captionPreset = captionPreset,
                captionLanguage = captionLanguage
            )
            statusMsg.value = "Saved layout & caption settings to project."
        }
    }
}
