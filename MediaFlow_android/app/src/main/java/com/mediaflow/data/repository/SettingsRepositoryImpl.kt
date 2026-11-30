package com.mediaflow.data.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.mediaflow.domain.model.AppSettings
import com.mediaflow.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class SettingsRepositoryImpl(private val dataStore: DataStore<Preferences>) : SettingsRepository {

    private object Keys {
        val DOWNLOAD_DIR = stringPreferencesKey("download_directory")
        val MAX_CONCURRENT = intPreferencesKey("max_concurrent_downloads")
        val DEFAULT_FORMAT = stringPreferencesKey("default_format")
        val THEME = stringPreferencesKey("theme")
        val NOTIFICATIONS = booleanPreferencesKey("notifications_enabled")
        val COBALT_API_URL = stringPreferencesKey("cobalt_api_url")
        val COBALT_API_KEY = stringPreferencesKey("cobalt_api_key")
    }

    override fun observe(): Flow<AppSettings> = dataStore.data.map { prefs ->
        AppSettings(
            downloadDirectory = prefs[Keys.DOWNLOAD_DIR] ?: "",
            maxConcurrentDownloads = prefs[Keys.MAX_CONCURRENT] ?: 2,
            defaultFormat = prefs[Keys.DEFAULT_FORMAT] ?: "bestaudio",
            theme = prefs[Keys.THEME] ?: "dark",
            notificationsEnabled = prefs[Keys.NOTIFICATIONS] ?: true,
            cobaltApiUrl = prefs[Keys.COBALT_API_URL] ?: "https://api.cobalt.tools/",
            cobaltApiKey = prefs[Keys.COBALT_API_KEY] ?: ""
        )
    }

    override suspend fun save(settings: AppSettings) {
        dataStore.edit { prefs ->
            prefs[Keys.DOWNLOAD_DIR] = settings.downloadDirectory
            prefs[Keys.MAX_CONCURRENT] = settings.maxConcurrentDownloads
            prefs[Keys.DEFAULT_FORMAT] = settings.defaultFormat
            prefs[Keys.THEME] = settings.theme
            prefs[Keys.NOTIFICATIONS] = settings.notificationsEnabled
            prefs[Keys.COBALT_API_URL] = settings.cobaltApiUrl
            prefs[Keys.COBALT_API_KEY] = settings.cobaltApiKey
        }
    }
}
