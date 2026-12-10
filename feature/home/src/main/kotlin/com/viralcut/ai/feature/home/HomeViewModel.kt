package com.viralcut.ai.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.viralcut.ai.core.common.model.ExportRecord
import com.viralcut.ai.core.common.model.ProcessingJobInfo
import com.viralcut.ai.core.common.model.ProcessingMode
import com.viralcut.ai.core.common.model.StorageStatus
import com.viralcut.ai.core.common.model.VideoProject
import com.viralcut.ai.core.database.repository.ProjectRepository
import com.viralcut.ai.core.modelmanager.ModelCatalogRepository
import com.viralcut.ai.core.modelmanager.ModelInstallStatus
import com.viralcut.ai.core.storage.StorageManager
import com.viralcut.ai.core.storage.UserPreferencesRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class HomeUiState(
    val recentProjects: List<VideoProject> = emptyList(),
    val installedModelsCount: Int = 0,
    val totalCatalogModelsCount: Int = 0,
    val storageStatus: StorageStatus? = null,
    val activeJobs: List<ProcessingJobInfo> = emptyList(),
    val recentExports: List<ExportRecord> = emptyList(),
    val processingMode: ProcessingMode = ProcessingMode.LOCAL_AI
)

@HiltViewModel
class HomeViewModel @Inject constructor(
    projectRepository: ProjectRepository,
    private val modelCatalogRepository: ModelCatalogRepository,
    private val storageManager: StorageManager,
    preferencesRepository: UserPreferencesRepository
) : ViewModel() {

    private val storageFlow = MutableStateFlow<StorageStatus?>(null)

    init {
        viewModelScope.launch {
            modelCatalogRepository.ensureCatalogSeeded()
            refreshStorage()
        }
    }

    fun refreshStorage() {
        viewModelScope.launch {
            storageFlow.value = storageManager.getStorageStatus()
        }
    }

    val uiState: StateFlow<HomeUiState> = combine(
        projectRepository.observeRecentProjects(limit = 5),
        modelCatalogRepository.observeModels(),
        storageFlow,
        projectRepository.observeActiveJobs(),
        projectRepository.observeAllExports(),
        preferencesRepository.preferences
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val projects = values[0] as List<VideoProject>
        @Suppress("UNCHECKED_CAST")
        val models = values[1] as List<com.viralcut.ai.core.modelmanager.ManagedAiModel>
        val storage = values[2] as StorageStatus?
        @Suppress("UNCHECKED_CAST")
        val jobs = values[3] as List<ProcessingJobInfo>
        @Suppress("UNCHECKED_CAST")
        val exports = values[4] as List<ExportRecord>
        val prefs = values[5] as com.viralcut.ai.core.common.model.UserPreferences

        HomeUiState(
            recentProjects = projects,
            installedModelsCount = models.count { it.status == ModelInstallStatus.INSTALLED },
            totalCatalogModelsCount = models.size,
            storageStatus = storage,
            activeJobs = jobs,
            recentExports = exports.take(5),
            processingMode = prefs.processingMode
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = HomeUiState()
    )
}
