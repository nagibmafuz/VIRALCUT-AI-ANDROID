package com.viralcut.ai.feature.models

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.viralcut.ai.core.common.model.StorageStatus
import com.viralcut.ai.core.modelmanager.ActiveDownloadMetrics
import com.viralcut.ai.core.modelmanager.CompatibilityStatus
import com.viralcut.ai.core.modelmanager.DeviceMemoryInfo
import com.viralcut.ai.core.modelmanager.ManagedAiModel
import com.viralcut.ai.core.modelmanager.ModelCompatibilityChecker
import com.viralcut.ai.core.modelmanager.ModelCompatibilityResult
import com.viralcut.ai.core.modelmanager.ModelDownloadManager
import com.viralcut.ai.core.modelmanager.ModelRepository
import com.viralcut.ai.core.modelmanager.ModelRuntimeRegistry
import com.viralcut.ai.core.modelmanager.ModelStorageCheck
import com.viralcut.ai.core.modelmanager.ModelStorageManager
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ModelCardUiItem(
    val model: ManagedAiModel,
    val compatibility: ModelCompatibilityResult,
    val storageCheck: ModelStorageCheck,
    val liveMetrics: ActiveDownloadMetrics?
)

data class ModelsUiState(
    val items: List<ModelCardUiItem> = emptyList(),
    val memoryInfo: DeviceMemoryInfo? = null,
    val storageStatus: StorageStatus? = null,
    val runtimeNotice: String? = null
)

@HiltViewModel
class ModelsViewModel @Inject constructor(
    private val modelRepository: ModelRepository,
    private val modelDownloadManager: ModelDownloadManager,
    private val compatibilityChecker: ModelCompatibilityChecker,
    private val modelStorageManager: ModelStorageManager,
    private val runtimeRegistry: ModelRuntimeRegistry
) : ViewModel() {

    private val memoryState = MutableStateFlow<DeviceMemoryInfo?>(null)
    private val storageState = MutableStateFlow<StorageStatus?>(null)
    private val noticeState = MutableStateFlow<String?>(null)

    init {
        viewModelScope.launch {
            modelRepository.ensureCatalogSeeded()
            refreshDiagnostics()
        }
    }

    fun refreshDiagnostics() {
        viewModelScope.launch {
            memoryState.value = modelRepository.getDeviceMemoryInfo()
            storageState.value = modelStorageManager.getStorageStatus()
        }
    }

    fun startOrResumeDownload(model: ManagedAiModel) {
        noticeState.value = null
        modelDownloadManager.startOrResumeDownload(model)
    }

    fun pauseDownload(modelId: String) {
        modelDownloadManager.pauseDownload(modelId)
    }

    fun cancelDownload(modelId: String) {
        modelDownloadManager.cancelDownload(modelId)
    }

    fun deleteModel(model: ManagedAiModel) {
        viewModelScope.launch {
            modelDownloadManager.deleteInstalledModel(model)
            refreshDiagnostics()
            noticeState.value = "Deleted '${model.name}' from device storage."
        }
    }

    fun testRuntimeAdapter(model: ManagedAiModel) {
        val path = model.localFilePath ?: return
        viewModelScope.launch {
            val runtime = runtimeRegistry.runtimeFor(model.category)
            if (runtime == null) {
                noticeState.value = "No runtime adapter registered for ${model.category.displayName}."
                return@launch
            }
            val result = runtime.loadModel(path)
            noticeState.value = result.fold(
                onSuccess = { "${runtime.familyId} loaded '${model.name}'." },
                onFailure = { it.message ?: "Runtime not yet integrated." }
            )
        }
    }

    val uiState: StateFlow<ModelsUiState> = combine(
        modelRepository.observeModels(),
        modelDownloadManager.liveMetrics,
        memoryState,
        storageState,
        noticeState
    ) { models, metricsMap, mem, storage, notice ->
        val safeMem = mem ?: DeviceMemoryInfo(0L, 0L)
        val availBytes = storage?.availableBytes ?: 0L

        val cardItems = models.map { model ->
            val remaining = (model.downloadSizeBytes - model.downloadedBytes).coerceAtLeast(0L)
            val required = remaining + ModelStorageManager.DEFAULT_SAFETY_MARGIN_BYTES
            val storageCheck = ModelStorageCheck(
                availableBytes = availBytes,
                requiredBytes = required,
                downloadSizeBytes = model.downloadSizeBytes,
                safetyMarginBytes = ModelStorageManager.DEFAULT_SAFETY_MARGIN_BYTES,
                hasEnoughSpace = availBytes >= required
            )
            val compat = if (mem != null && storage != null) {
                compatibilityChecker.evaluate(model, safeMem, storageCheck)
            } else {
                ModelCompatibilityResult(
                    status = CompatibilityStatus.COMPATIBLE_WITH_WARNING,
                    reasons = listOf("Checking device RAM and storage...")
                )
            }
            ModelCardUiItem(
                model = model,
                compatibility = compat,
                storageCheck = storageCheck,
                liveMetrics = metricsMap[model.id]
            )
        }

        ModelsUiState(
            items = cardItems,
            memoryInfo = mem,
            storageStatus = storage,
            runtimeNotice = notice
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ModelsUiState()
    )
}
