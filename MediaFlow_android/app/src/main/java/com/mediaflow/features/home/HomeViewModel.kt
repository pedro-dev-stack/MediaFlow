package com.mediaflow.features.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mediaflow.domain.model.DownloadJob
import com.mediaflow.domain.model.DownloadStatus
import com.mediaflow.domain.model.MediaFormat
import com.mediaflow.domain.model.MediaInfo
import com.mediaflow.domain.usecase.ExtractMediaUseCase
import com.mediaflow.domain.usecase.ObserveDownloadsUseCase
import com.mediaflow.domain.usecase.ObserveSettingsUseCase
import com.mediaflow.domain.usecase.SaveSettingsUseCase
import com.mediaflow.domain.usecase.StartDownloadUseCase
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

data class HomeUiState(
    val url: String = "",
    val isExtracting: Boolean = false,
    val mediaInfo: MediaInfo? = null,
    val extractionError: String? = null
)

private val TERMINAL_STATUSES = setOf(
    DownloadStatus.COMPLETED,
    DownloadStatus.FAILED,
    DownloadStatus.CANCELLED
)

class HomeViewModel(
    private val extractMedia: ExtractMediaUseCase,
    private val startDownload: StartDownloadUseCase,
    private val observeDownloads: ObserveDownloadsUseCase,
    private val observeSettings: ObserveSettingsUseCase,
    private val saveSettings: SaveSettingsUseCase
) : ViewModel() {

    private val _state = MutableStateFlow(HomeUiState())
    val state: StateFlow<HomeUiState> = _state.asStateFlow()

    // Eventos pontuais (snackbar)
    private val _events = Channel<String>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    /** Quantidade de downloads ainda em andamento (mostrada na Home). */
    val activeDownloadCount: StateFlow<Int> = observeDownloads()
        .map { jobs -> jobs.count { it.status !in TERMINAL_STATUSES } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val settings = observeSettings()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    fun onUrlChange(url: String) {
        _state.update { it.copy(url = url, extractionError = null, mediaInfo = null) }
    }

    fun extract(url: String) {
        val trimmed = url.trim()
        if (trimmed.isEmpty() || _state.value.isExtracting) return
        viewModelScope.launch {
            _state.update { it.copy(isExtracting = true, extractionError = null, mediaInfo = null) }
            try {
                val media = extractMedia(trimmed)
                _state.update { it.copy(isExtracting = false, mediaInfo = media) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val message = generateSequence(e as Throwable) { it.cause }
                    .mapNotNull { it.message?.trim()?.takeIf(String::isNotBlank) }
                    .firstOrNull()
                    ?: "Could not extract streams from this URL."
                _state.update {
                    it.copy(isExtracting = false, extractionError = message)
                }
            }
        }
    }

    fun download(media: MediaInfo, format: MediaFormat, outputPath: String) {
        viewModelScope.launch {
            val job = DownloadJob(
                id = UUID.randomUUID().toString(),
                mediaInfo = media,
                format = format,
                outputPath = outputPath,
                status = DownloadStatus.PENDING,
                downloadUrl = format.downloadUrl,
                audioUrl = format.audioUrl
            )
            startDownload(job)
        }
    }

    fun resetPreview() {
        _state.update { it.copy(mediaInfo = null, extractionError = null) }
    }
}