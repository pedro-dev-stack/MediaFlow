package com.mediaflow.domain.usecase

import android.content.Context
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.mediaflow.data.engine.DownloadWorker
import com.mediaflow.domain.model.DownloadJob
import com.mediaflow.domain.repository.DownloadRepository

class StartDownloadUseCase(
    private val repository: DownloadRepository,
    private val context: Context
) {
    suspend operator fun invoke(job: DownloadJob) {
        repository.insert(job)
        enqueueWork(job)
    }

    private fun enqueueWork(job: DownloadJob) {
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
        WorkManager.getInstance(context)
            .enqueueUniqueWork(job.id, ExistingWorkPolicy.REPLACE, workRequest)
    }
}
