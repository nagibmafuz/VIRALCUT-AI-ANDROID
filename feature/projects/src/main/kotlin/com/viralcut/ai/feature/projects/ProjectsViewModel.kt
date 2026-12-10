package com.viralcut.ai.feature.projects

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.viralcut.ai.core.common.model.ExportRecord
import com.viralcut.ai.core.common.model.MediaSourceType
import com.viralcut.ai.core.common.model.VideoProject
import com.viralcut.ai.core.database.repository.ProjectRepository
import com.viralcut.ai.core.storage.StorageManager
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ProjectListItem(
    val project: VideoProject,
    val isSourceAccessible: Boolean
)

data class ProjectsUiState(
    val query: String = "",
    val projects: List<ProjectListItem> = emptyList(),
    val exports: List<ExportRecord> = emptyList()
)

@HiltViewModel
class ProjectsViewModel @Inject constructor(
    private val projectRepository: ProjectRepository,
    private val storageManager: StorageManager
) : ViewModel() {

    private val searchQuery = MutableStateFlow("")

    val uiState: StateFlow<ProjectsUiState> = combine(
        searchQuery,
        projectRepository.observeAllProjects(),
        projectRepository.observeAllExports()
    ) { q, projects, exports ->
        val filtered = if (q.isBlank()) {
            projects
        } else {
            projects.filter { it.name.contains(q.trim(), ignoreCase = true) }
        }
        val items = filtered.map { project ->
            val accessible = if (project.sourceType == MediaSourceType.LOCAL_FILE) {
                storageManager.isUriAccessible(project.sourceUri)
            } else {
                false
            }
            ProjectListItem(project = project, isSourceAccessible = accessible)
        }
        ProjectsUiState(
            query = q,
            projects = items,
            exports = exports
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ProjectsUiState()
    )

    fun onQueryChanged(query: String) {
        searchQuery.value = query
    }

    fun renameProject(projectId: String, newName: String) {
        viewModelScope.launch {
            projectRepository.renameProject(projectId, newName)
        }
    }

    fun duplicateProject(projectId: String) {
        viewModelScope.launch {
            projectRepository.duplicateProject(projectId)
        }
    }

    fun deleteProject(projectId: String) {
        viewModelScope.launch {
            projectRepository.deleteProject(projectId)
        }
    }
}
