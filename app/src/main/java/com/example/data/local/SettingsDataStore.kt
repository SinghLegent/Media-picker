package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.model.AudioBitrate
import com.example.domain.model.AudioFormatOption
import com.example.domain.model.SaveLocationMode
import com.example.domain.model.ThemeMode
import com.example.domain.model.UserSettings
import com.example.domain.model.VideoQualityPreference
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "media_vault_settings")

class SettingsDataStore(private val context: Context) {

    private object Keys {
        val DEFAULT_VIDEO_QUALITY = stringPreferencesKey("default_video_quality")
        val DEFAULT_AUDIO_FORMAT = stringPreferencesKey("default_audio_format")
        val DEFAULT_AUDIO_BITRATE = stringPreferencesKey("default_audio_bitrate")
        val DEFAULT_SAVE_LOCATION = stringPreferencesKey("default_save_location")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val PERSONAL_ADAPTER_URL = stringPreferencesKey("personal_adapter_url")
    }

    val settingsFlow: Flow<UserSettings> = context.settingsDataStore.data.map { prefs ->
        UserSettings(
            defaultVideoQuality = prefs[Keys.DEFAULT_VIDEO_QUALITY]
                ?.let { runCatching { VideoQualityPreference.valueOf(it) }.getOrNull() }
                ?: VideoQualityPreference.HIGHEST,
            defaultAudioFormat = prefs[Keys.DEFAULT_AUDIO_FORMAT]
                ?.let { runCatching { AudioFormatOption.valueOf(it) }.getOrNull() }
                ?: AudioFormatOption.M4A,
            defaultAudioBitrate = prefs[Keys.DEFAULT_AUDIO_BITRATE]
                ?.let { runCatching { AudioBitrate.valueOf(it) }.getOrNull() }
                ?: AudioBitrate.KBPS_256,
            defaultSaveLocation = prefs[Keys.DEFAULT_SAVE_LOCATION]
                ?.let { runCatching { SaveLocationMode.valueOf(it) }.getOrNull() }
                ?: SaveLocationMode.VAULT_AND_MEDIASTORE,
            themeMode = prefs[Keys.THEME_MODE]
                ?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() }
                ?: ThemeMode.DARK,
            personalAdapterBaseUrl = prefs[Keys.PERSONAL_ADAPTER_URL] ?: ""
        )
    }

    suspend fun updateVideoQuality(value: VideoQualityPreference) {
        context.settingsDataStore.edit { it[Keys.DEFAULT_VIDEO_QUALITY] = value.name }
    }

    suspend fun updateAudioFormat(value: AudioFormatOption) {
        context.settingsDataStore.edit { it[Keys.DEFAULT_AUDIO_FORMAT] = value.name }
    }

    suspend fun updateAudioBitrate(value: AudioBitrate) {
        context.settingsDataStore.edit { it[Keys.DEFAULT_AUDIO_BITRATE] = value.name }
    }

    suspend fun updateSaveLocation(value: SaveLocationMode) {
        context.settingsDataStore.edit { it[Keys.DEFAULT_SAVE_LOCATION] = value.name }
    }

    suspend fun updateThemeMode(value: ThemeMode) {
        context.settingsDataStore.edit { it[Keys.THEME_MODE] = value.name }
    }

    suspend fun updatePersonalAdapterUrl(url: String) {
        context.settingsDataStore.edit { it[Keys.PERSONAL_ADAPTER_URL] = url.trim() }
    }
}
