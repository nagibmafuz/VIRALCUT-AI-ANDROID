package com.viralcut.ai.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.viralcut.ai.core.common.model.ExportFrameRate
import com.viralcut.ai.core.common.model.ExportResolution
import com.viralcut.ai.core.common.model.ProcessingMode
import com.viralcut.ai.core.common.model.StorageStatus
import com.viralcut.ai.core.common.model.UserPreferences
import com.viralcut.ai.core.common.util.TimeAndFormatters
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

data class SettingsUiState(
    val preferences: UserPreferences = UserPreferences(),
    val hasYouTubeApiKey: Boolean = false,
    val storageStatus: StorageStatus? = null,
    val statusMessage: String? = null
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val preferencesRepository: UserPreferencesRepository,
    private val storageManager: StorageManager
) : ViewModel() {

    private val storageState = MutableStateFlow<StorageStatus?>(null)
    private val messageState = MutableStateFlow<String?>(null)

    init {
        refreshStorage()
    }

    fun refreshStorage() {
        viewModelScope.launch {
            storageState.value = storageManager.getStorageStatus()
        }
    }

    fun setProcessingMode(mode: ProcessingMode) {
        viewModelScope.launch {
            preferencesRepository.setProcessingMode(mode)
            if (mode == ProcessingMode.LOCAL_AI) {
                preferencesRepository.setCloudConsent(false)
            }
        }
    }

    fun setCloudConsent(granted: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setCloudConsent(granted)
        }
    }

    fun setDefaultClipDuration(seconds: Int) {
        viewModelScope.launch {
            preferencesRepository.setDefaultClipDuration(seconds)
        }
    }

    fun setDefaultExportResolution(resolution: ExportResolution) {
        viewModelScope.launch {
            preferencesRepository.setDefaultExportResolution(resolution)
        }
    }

    fun setDefaultExportFrameRate(frameRate: ExportFrameRate) {
        viewModelScope.launch {
            preferencesRepository.setDefaultExportFrameRate(frameRate)
        }
    }

    fun setAutoDeleteCache(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setAutoDeleteTempCache(enabled)
        }
    }

    fun saveYouTubeApiKey(key: String) {
        viewModelScope.launch {
            preferencesRepository.saveYouTubeDataApiKey(key)
            messageState.value = if (key.isBlank()) {
                "Cleared YouTube Data API key."
            } else {
                "Saved user-supplied YouTube Data API key locally."
            }
        }
    }

    fun clearWorkingCache() {
        viewModelScope.launch {
            val freed = storageManager.clearWorkingCache()
            storageState.value = storageManager.getStorageStatus()
            messageState.value = "Cleared ${TimeAndFormatters.formatBytes(freed)} from working cache."
        }
    }

    val uiState: StateFlow<SettingsUiState> = combine(
        preferencesRepository.preferences,
        preferencesRepository.hasYouTubeApiKey,
        storageState,
        messageState
    ) { prefs, hasKey, storage, msg ->
        SettingsUiState(
            preferences = prefs,
            hasYouTubeApiKey = hasKey,
            storageStatus = storage,
            statusMessage = msg
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SettingsUiState()
    )
}
