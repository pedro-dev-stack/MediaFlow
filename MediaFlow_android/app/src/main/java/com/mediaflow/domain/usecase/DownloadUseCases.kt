package com.mediaflow.domain.usecase

import com.mediaflow.domain.model.DownloadJob
import com.mediaflow.domain.model.DownloadStatus
import com.mediaflow.domain.repository.DownloadRepository
import kotlinx.coroutines.flow.Flow

class ObserveDownloadsUseCase(private val repository: DownloadRepository) {
    operator fun invoke(): Flow<List<DownloadJob>> = repository.observeAll()
}

class CancelDownloadUseCase(private val repository: DownloadRepository) {
    suspend operator fun invoke(id: String) =
        repository.updateStatus(id, DownloadStatus.CANCELLED)
}

class RetryDownloadUseCase(private val repository: DownloadRepository) {
    suspend operator fun invoke(id: String) =
        repository.updateStatus(id, DownloadStatus.PENDING, progress = 0)
}

class RemoveDownloadUseCase(private val repository: DownloadRepository) {
    suspend operator fun invoke(id: String) = repository.remove(id)
}

class ClearFinishedDownloadsUseCase(private val repository: DownloadRepository) {
    suspend operator fun invoke() = repository.clearFinished()
}
