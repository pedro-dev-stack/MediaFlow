package com.mediaflow.domain.usecase

import com.mediaflow.data.engine.DownloadScheduler
import com.mediaflow.domain.model.DownloadJob
import com.mediaflow.domain.repository.DownloadRepository

class StartDownloadUseCase(
    private val repository: DownloadRepository,
    private val scheduler: DownloadScheduler
) {
    suspend operator fun invoke(job: DownloadJob) {
        repository.insert(job)
        // Fila de verdade: entra na vaga livre ou fica "Queued" até sobrar uma
        scheduler.enqueue(job.id)
    }
}
