package com.viralcut.ai.core.storage

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.viralcut.ai.core.common.model.CaptionLanguage
import com.viralcut.ai.core.common.model.ExportFrameRate
import com.viralcut.ai.core.common.model.ExportResolution
import com.viralcut.ai.core.common.model.ProcessingMode
import com.viralcut.ai.core.common.model.UserPreferences
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "viralcut_preferences"
)

@Singleton
class UserPreferencesRepository @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private object Keys {
        val PROCESSING_MODE = stringPreferencesKey("processing_mode")
        val CLOUD_CONSENT = booleanPreferencesKey("cloud_upload_consent")
        val DEFAULT_DURATION_SEC = intPreferencesKey("default_clip_duration_sec")
        val DEFAULT_EXPORT_RES = stringPreferencesKey("default_export_resolution")
        val DEFAULT_EXPORT_FPS = stringPreferencesKey("default_export_fps")
        val DEFAULT_CAPTION_LANG = stringPreferencesKey("default_caption_language")
        val AUTO_DELETE_CACHE = booleanPreferencesKey("auto_delete_temp_cache")
        val YOUTUBE_API_KEY_CONFIGURED = stringPreferencesKey("youtube_data_api_key")
    }

    val preferences: Flow<UserPreferences> = context.settingsDataStore.data.map { prefs ->
        UserPreferences(
            processingMode = runCatching {
                ProcessingMode.valueOf(prefs[Keys.PROCESSING_MODE] ?: ProcessingMode.LOCAL_AI.name)
            }.getOrDefault(ProcessingMode.LOCAL_AI),
            cloudUploadConsentGranted = prefs[Keys.CLOUD_CONSENT] ?: false,
            defaultClipDurationSec = prefs[Keys.DEFAULT_DURATION_SEC] ?: 30,
            defaultExportResolution = runCatching {
                ExportResolution.valueOf(
                    prefs[Keys.DEFAULT_EXPORT_RES] ?: ExportResolution.RES_1080P.name
                )
            }.getOrDefault(ExportResolution.RES_1080P),
            defaultExportFrameRate = runCatching {
                ExportFrameRate.valueOf(
                    prefs[Keys.DEFAULT_EXPORT_FPS] ?: ExportFrameRate.SOURCE_FPS.name
                )
            }.getOrDefault(ExportFrameRate.SOURCE_FPS),
            defaultCaptionLanguage = CaptionLanguage.entries.firstOrNull {
                it.code == prefs[Keys.DEFAULT_CAPTION_LANG]
            } ?: CaptionLanguage.ENGLISH,
            autoDeleteTempCache = prefs[Keys.AUTO_DELETE_CACHE] ?: true
        )
    }

    val hasYouTubeApiKey: Flow<Boolean> = context.settingsDataStore.data.map { prefs ->
        !prefs[Keys.YOUTUBE_API_KEY_CONFIGURED].isNullOrBlank()
    }

    suspend fun getYouTubeDataApiKey(): String? {
        return context.settingsDataStore.data.first()[Keys.YOUTUBE_API_KEY_CONFIGURED]
            ?.takeIf { it.isNotBlank() }
    }

    suspend fun setProcessingMode(mode: ProcessingMode) {
        context.settingsDataStore.edit { it[Keys.PROCESSING_MODE] = mode.name }
    }

    suspend fun setCloudConsent(granted: Boolean) {
        context.settingsDataStore.edit { it[Keys.CLOUD_CONSENT] = granted }
    }

    suspend fun setDefaultClipDuration(seconds: Int) {
        context.settingsDataStore.edit { it[Keys.DEFAULT_DURATION_SEC] = seconds.coerceIn(10, 120) }
    }

    suspend fun setDefaultExportResolution(resolution: ExportResolution) {
        context.settingsDataStore.edit { it[Keys.DEFAULT_EXPORT_RES] = resolution.name }
    }

    suspend fun setDefaultExportFrameRate(frameRate: ExportFrameRate) {
        context.settingsDataStore.edit { it[Keys.DEFAULT_EXPORT_FPS] = frameRate.name }
    }

    suspend fun setDefaultCaptionLanguage(language: CaptionLanguage) {
        context.settingsDataStore.edit { it[Keys.DEFAULT_CAPTION_LANG] = language.code }
    }

    suspend fun setAutoDeleteTempCache(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.AUTO_DELETE_CACHE] = enabled }
    }

    suspend fun saveYouTubeDataApiKey(apiKey: String) {
        context.settingsDataStore.edit { prefs ->
            val clean = apiKey.trim()
            if (clean.isEmpty()) {
                prefs.remove(Keys.YOUTUBE_API_KEY_CONFIGURED)
            } else {
                prefs[Keys.YOUTUBE_API_KEY_CONFIGURED] = clean
            }
        }
    }
}
