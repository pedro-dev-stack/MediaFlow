package com.mediaflow.features.queue

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.mediaflow.data.engine.DownloadWorker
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

    fun retry(id: String, context: Context) = viewModelScope.launch {
        retryDownload(id)
        val job = jobs.value.find { it.id == id } ?: return@launch
        enqueueWork(context, job)
    }

    fun remove(id: String) = viewModelScope.launch { removeDownload(id) }

    fun clearFinished() = viewModelScope.launch { clearFinished.invoke() }

    fun enqueueWork(context: Context, job: DownloadJob) {
        val input = Data.Builder()
            .putString(DownloadWorker.KEY_JOB_ID, job.id)
            .putString(DownloadWorker.KEY_URL, job.mediaInfo.webpageUrl)
            .putString(DownloadWorker.KEY_OUTPUT_PATH, job.outputPath)
            .putString(DownloadWorker.KEY_TITLE, job.mediaInfo.title)
            .apply {
                job.downloadUrl?.let { putString(DownloadWorker.KEY_DOWNLOAD_URL, it) }
                job.audioUrl?.let { putString(DownloadWorker.KEY_AUDIO_URL, it) }
            }
            .build()
        val workRequest = OneTimeWorkRequestBuilder<DownloadWorker>()
            .setInputData(input)
            .addTag(job.id)
            .build()

        // Nome único = nunca existem dois workers para o mesmo job
        WorkManager.getInstance(context.applicationContext)
            .enqueueUniqueWork(job.id, ExistingWorkPolicy.REPLACE, workRequest)
    }
}