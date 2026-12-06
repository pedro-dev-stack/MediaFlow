package com.mediaflow.domain.usecase

import android.content.Context
import androidx.work.WorkManager
import com.mediaflow.data.engine.DownloadScheduler
import com.mediaflow.domain.model.DownloadJob
import com.mediaflow.domain.model.DownloadStatus
import com.mediaflow.domain.repository.DownloadRepository
import kotlinx.coroutines.flow.Flow
import java.io.File

class ObserveDownloadsUseCase(private val repository: DownloadRepository) {
    operator fun invoke(): Flow<List<DownloadJob>> = repository.observeAll()
}

/**
 * Antes só gravava `cancelled` no banco: o worker continuava baixando, publicava o
 * arquivo e ainda sobrescrevia o status para `completed`.
 */
class CancelDownloadUseCase(
    private val repository: DownloadRepository,
    private val scheduler: DownloadScheduler
) {
    suspend operator fun invoke(id: String) {
        scheduler.cancel(id)
        repository.updateStatus(id, DownloadStatus.CANCELLED, progress = 0)
    }
}

class RetryDownloadUseCase(
    private val repository: DownloadRepository,
    private val scheduler: DownloadScheduler
) {
    suspend operator fun invoke(id: String) {
        repository.updateStatus(id, DownloadStatus.PENDING, progress = 0)
        // Re-enfileira de verdade, respeitando o limite de downloads simultâneos
        scheduler.enqueue(id)
    }
}

class RemoveDownloadUseCase(
    private val repository: DownloadRepository,
    private val context: Context
) {
    suspend operator fun invoke(id: String) {
        WorkManager.getInstance(context).cancelUniqueWork(id)
        runCatching { File(context.filesDir, "partial/$id").deleteRecursively() }
        repository.remove(id)
    }
}

class ClearFinishedDownloadsUseCase(private val repository: DownloadRepository) {
    suspend operator fun invoke() = repository.clearFinished()
}
