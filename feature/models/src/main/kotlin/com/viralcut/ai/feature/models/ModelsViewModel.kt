package com.viralcut.ai.feature.models

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.viralcut.ai.core.common.model.StorageStatus
import com.viralcut.ai.core.modelmanager.DeviceMemoryInfo
import com.viralcut.ai.core.modelmanager.ManagedAiModel
import com.viralcut.ai.core.modelmanager.ModelCatalogRepository
import com.viralcut.ai.core.storage.StorageManager
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ModelsUiState(
    val models: List<ManagedAiModel> = emptyList(),
    val memoryInfo: DeviceMemoryInfo? = null,
    val storageStatus: StorageStatus? = null,
    val storageWarningMessage: String? = null
)

@HiltViewModel
class ModelsViewModel @Inject constructor(
    private val modelCatalogRepository: ModelCatalogRepository,
    private val storageManager: StorageManager
) : ViewModel() {

    private val memoryState = MutableStateFlow<DeviceMemoryInfo?>(null)
    private val storageState = MutableStateFlow<StorageStatus?>(null)
    private val warningState = MutableStateFlow<String?>(null)

    init {
        viewModelScope.launch {
            modelCatalogRepository.ensureCatalogSeeded()
            refreshDiagnostics()
        }
    }

    fun refreshDiagnostics() {
        viewModelScope.launch {
            memoryState.value = modelCatalogRepository.getDeviceMemoryInfo()
            storageState.value = storageManager.getStorageStatus()
        }
    }

    fun checkCompatibilityForModel(model: ManagedAiModel) {
        viewModelScope.launch {
            val hasSpace = modelCatalogRepository.hasEnoughStorageForModel(model.downloadSizeBytes)
            val mem = memoryState.value
            val totalRamMb = (mem?.totalRamBytes ?: 0L) / (1024L * 1024L)
            warningState.value = when {
                !hasSpace -> "Insufficient free storage for ${model.name}. Clear cache or free space before Phase 3 download."
                totalRamMb in 1 until model.requiredRamMb.toLong() ->
                    "${model.name} estimates ${model.requiredRamMb} MB RAM, which may exceed device capacity ($totalRamMb MB total)."
                else -> "${model.name} fits device RAM & free storage. Direct binary download & runtime loading arrive in Phase 3."
            }
        }
    }

    val uiState: StateFlow<ModelsUiState> = combine(
        modelCatalogRepository.observeModels(),
        memoryState,
        storageState,
        warningState
    ) { models, mem, storage, warning ->
        ModelsUiState(
            models = models,
            memoryInfo = mem,
            storageStatus = storage,
            storageWarningMessage = warning
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ModelsUiState()
    )
}
