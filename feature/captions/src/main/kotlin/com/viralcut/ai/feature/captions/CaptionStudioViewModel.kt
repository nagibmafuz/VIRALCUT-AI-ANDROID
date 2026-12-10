package com.viralcut.ai.feature.captions

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.viralcut.ai.core.common.model.CaptionLanguage
import com.viralcut.ai.core.common.model.CaptionPreset
import com.viralcut.ai.core.storage.UserPreferencesRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class CaptionStudioUiState(
    val selectedPreset: CaptionPreset = CaptionPreset.MODERN_CREATOR,
    val selectedLanguage: CaptionLanguage = CaptionLanguage.ENGLISH,
    val sampleTranscript: String = "This is how your auto-generated captions will appear before MP4 export.",
    val fontSizeSp: Float = 22f,
    val maxCharsPerLine: Int = 26,
    val wordHighlightEnabled: Boolean = true
)

@HiltViewModel
class CaptionStudioViewModel @Inject constructor(
    private val preferencesRepository: UserPreferencesRepository
) : ViewModel() {

    private val preset = MutableStateFlow(CaptionPreset.MODERN_CREATOR)
    private val sampleText = MutableStateFlow(
        "This is how your auto-generated captions will appear before MP4 export."
    )
    private val fontSize = MutableStateFlow(22f)
    private val maxChars = MutableStateFlow(26)
    private val wordHighlight = MutableStateFlow(true)

    val uiState: StateFlow<CaptionStudioUiState> = combine(
        preset,
        preferencesRepository.preferences,
        sampleText,
        fontSize,
        maxChars,
        wordHighlight
    ) { values ->
        val p = values[0] as CaptionPreset
        val prefs = values[1] as com.viralcut.ai.core.common.model.UserPreferences
        val text = values[2] as String
        val size = values[3] as Float
        val chars = values[4] as Int
        val highlight = values[5] as Boolean
        CaptionStudioUiState(
            selectedPreset = p,
            selectedLanguage = prefs.defaultCaptionLanguage,
            sampleTranscript = text,
            fontSizeSp = size,
            maxCharsPerLine = chars,
            wordHighlightEnabled = highlight
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = CaptionStudioUiState()
    )

    fun selectPreset(newPreset: CaptionPreset) {
        preset.value = newPreset
    }

    fun selectLanguage(language: CaptionLanguage) {
        viewModelScope.launch {
            preferencesRepository.setDefaultCaptionLanguage(language)
        }
    }

    fun updateSampleText(text: String) {
        sampleText.value = text
    }

    fun updateFontSize(sizeSp: Float) {
        fontSize.value = sizeSp
    }

    fun updateMaxChars(chars: Int) {
        maxChars.value = chars
    }

    fun setWordHighlight(enabled: Boolean) {
        wordHighlight.value = enabled
    }
}
