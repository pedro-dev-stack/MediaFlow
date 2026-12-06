package com.mediaflow.features.queue

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mediaflow.domain.model.DownloadJob
import com.mediaflow.domain.model.DownloadStatus
import com.mediaflow.domain.usecase.CancelDownloadUseCase
import com.mediaflow.domain.usecase.ClearFinishedDownloadsUseCase
import com.mediaflow.domain.usecase.ObserveDownloadsUseCase
import com.mediaflow.domain.usecase.RemoveDownloadUseCase
import com.mediaflow.domain.usecase.RetryDownloadUseCase
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private val TERMINAL_STATUSES = setOf(
    DownloadStatus.COMPLETED,
    DownloadStatus.FAILED,
    DownloadStatus.CANCELLED
)

data class QueueUiState(
    val active: List<DownloadJob> = emptyList(),
    val finished: List<DownloadJob> = emptyList()
) {
    val total: Int get() = active.size + finished.size
    val isEmpty: Boolean get() = total == 0
}

class QueueViewModel(
    observeDownloads: ObserveDownloadsUseCase,
    private val cancelDownload: CancelDownloadUseCase,
    private val retryDownload: RetryDownloadUseCase,
    private val removeDownload: RemoveDownloadUseCase,
    private val clearFinished: ClearFinishedDownloadsUseCase
) : ViewModel() {

    val jobs: StateFlow<List<DownloadJob>> = observeDownloads()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /** Lista já separada para a UI: em progresso x finalizados. */
    val uiState: StateFlow<QueueUiState> = jobs
        .map { list ->
            QueueUiState(
                active = list.filter { it.status !in TERMINAL_STATUSES },
                finished = list.filter { it.status in TERMINAL_STATUSES }
            )
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), QueueUiState())

    fun cancel(id: String) = viewModelScope.launch { cancelDownload(id) }

    /**
     * O `Context` fica na assinatura por compatibilidade com a tela; quem enfileira
     * agora é o use case (fila única, com limite).
     */
    fun retry(id: String, @Suppress("UNUSED_PARAMETER") context: Context) =
        viewModelScope.launch { retryDownload(id) }

    fun remove(id: String) = viewModelScope.launch { removeDownload(id) }

    fun clearFinished() = viewModelScope.launch { clearFinished.invoke() }
}