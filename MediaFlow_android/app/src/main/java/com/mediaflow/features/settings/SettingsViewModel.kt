package com.mediaflow.features.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mediaflow.domain.model.AppSettings
import com.mediaflow.domain.usecase.ObserveSettingsUseCase
import com.mediaflow.domain.usecase.SaveSettingsUseCase
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SettingsState(
    val downloadDirectory: String = "",
    val theme: String = "dark",
    val maxConcurrentDownloads: Int = 2,
    val notificationsEnabled: Boolean = true
)

class SettingsViewModel(
    observeSettings: ObserveSettingsUseCase,
    private val saveSettings: SaveSettingsUseCase
) : ViewModel() {

    companion object {
        const val MIN_CONCURRENT = 1
        const val MAX_CONCURRENT = 5
        private val VALID_THEMES = setOf("light", "dark", "system")
    }

    val state: StateFlow<SettingsState> = observeSettings()
        .map { it.toUiState() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SettingsState())

    private fun AppSettings.toUiState() = SettingsState(
        downloadDirectory = downloadDirectory,
        theme = theme,
        maxConcurrentDownloads = maxConcurrentDownloads,
        notificationsEnabled = notificationsEnabled
    )

    private fun save(block: SettingsState.() -> SettingsState) {
        viewModelScope.launch {
            val current = state.value.block()
            saveSettings(
                AppSettings(
                    downloadDirectory = current.downloadDirectory,
                    maxConcurrentDownloads = current.maxConcurrentDownloads,
                    theme = current.theme,
                    notificationsEnabled = current.notificationsEnabled
                )
            )
        }
    }

    fun setTheme(theme: String) {
        if (theme in VALID_THEMES) save { copy(theme = theme) }
    }

    fun setDownloadDirectory(path: String) = save { copy(downloadDirectory = path) }

    fun setMaxConcurrentDownloads(value: Int) =
        save { copy(maxConcurrentDownloads = value.coerceIn(MIN_CONCURRENT, MAX_CONCURRENT)) }

    fun setNotificationsEnabled(enabled: Boolean) = save { copy(notificationsEnabled = enabled) }
}