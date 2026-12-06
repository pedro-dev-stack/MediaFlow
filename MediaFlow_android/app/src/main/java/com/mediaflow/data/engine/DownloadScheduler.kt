package com.mediaflow.data.engine

import android.content.Context
import androidx.work.Constraints
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.mediaflow.data.local.dao.DownloadDao
import com.mediaflow.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Fila real de downloads.
 *
 * Antes, cada download virava um `WorkRequest` solto: o stepper "Concurrent downloads"
 * não tinha efeito e nada ficava realmente "Queued". Agora só `maxConcurrentDownloads`
 * workers existem por vez, e quando um termina o próximo entra sozinho.
 */
class DownloadScheduler(
    private val context: Context,
    private val downloadDao: DownloadDao,
    private val settingsRepository: SettingsRepository
) {

    private val mutex = Mutex()

    /** Enfileira o job se houver vaga; senão ele fica como "Queued" no banco. */
    suspend fun enqueue(jobId: String) {
        mutex.withLock {
            val max = maxConcurrent()
            val running = downloadDao.countEnqueued()
            if (running < max) {
                start(jobId)
            }
        }
    }

    /** Acorda os próximos pendentes (chamado quando um worker termina ou é cancelado). */
    suspend fun pump() {
        mutex.withLock {
            val max = maxConcurrent()
            var running = downloadDao.countEnqueued()
            while (running < max) {
                val next = downloadDao.nextPending() ?: break
                start(next.id)
                running++
            }
        }
    }

    /** Libera a vaga do job e já tenta iniciar o próximo. */
    suspend fun release(jobId: String) {
        mutex.withLock {
            downloadDao.markEnqueued(jobId, false)
        }
        pump()
    }

    /** Para o worker de verdade e libera a vaga. */
    suspend fun cancel(jobId: String) {
        WorkManager.getInstance(context).cancelUniqueWork(jobId)
        release(jobId)
    }

    private suspend fun maxConcurrent(): Int {
        val configured = runCatching {
            settingsRepository.observe().first().maxConcurrentDownloads
        }.getOrDefault(2)
        return configured.coerceAtLeast(1)
    }

    private suspend fun start(jobId: String) {
        val input = inputDataFor(jobId) ?: return
        downloadDao.markEnqueued(jobId, true)

        val request = OneTimeWorkRequestBuilder<DownloadWorker>()
            .setInputData(input)
            // Não começa sem rede (antes o worker começava e falhava na hora)
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build()
            )
            .addTag(jobId)
            .build()

        WorkManager.getInstance(context)
            .enqueueUniqueWork(jobId, ExistingWorkPolicy.REPLACE, request)
    }

    /** Fonte única dos dados do worker — antes isso era copiado em dois lugares. */
    private suspend fun inputDataFor(jobId: String): Data? {
        val entity = downloadDao.getById(jobId) ?: return null
        return Data.Builder()
            .putString(DownloadWorker.KEY_JOB_ID, entity.id)
            .putString(DownloadWorker.KEY_URL, entity.url)
            .putString(DownloadWorker.KEY_OUTPUT_PATH, entity.outputPath)
            .putString(DownloadWorker.KEY_TITLE, entity.title)
            .apply {
                entity.downloadUrl?.takeIf { it.isNotBlank() }
                    ?.let { putString(DownloadWorker.KEY_DOWNLOAD_URL, it) }
                entity.audioUrl?.takeIf { it.isNotBlank() }
                    ?.let { putString(DownloadWorker.KEY_AUDIO_URL, it) }
            }
            .build()
    }
}
