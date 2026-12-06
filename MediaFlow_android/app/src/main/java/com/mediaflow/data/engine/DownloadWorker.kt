package com.mediaflow.data.engine

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.mediaflow.data.local.AppDatabase
import com.mediaflow.data.local.entity.HistoryEntity
import com.mediaflow.domain.repository.HistoryRepository
import com.mediaflow.domain.repository.SettingsRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import java.io.File

class DownloadWorker(
    private val context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params), KoinComponent {

    private val db: AppDatabase by inject()
    private val engine: DownloadEngine by inject()
    private val scheduler: DownloadScheduler by inject()
    private val settingsRepository: SettingsRepository by inject()
    private val historyRepository: HistoryRepository by inject()

    companion object {
        const val KEY_JOB_ID = "job_id"
        const val KEY_URL = "url"
        const val KEY_DOWNLOAD_URL = "download_url"
        const val KEY_AUDIO_URL = "audio_url"
        const val KEY_OUTPUT_PATH = "output_path"
        const val KEY_TITLE = "title"
        const val KEY_OUTPUT = "output_path_result"
        const val CHANNEL_ID = "mediaflow_downloads"
        const val NOTIFICATION_ID_BASE = 1000
    }

    override suspend fun doWork(): Result {
        val jobId = inputData.getString(KEY_JOB_ID) ?: return Result.failure()
        return try {
            performDownload(jobId)
        } finally {
            // Libera a vaga da fila e já tenta iniciar o próximo
            runCatching { scheduler.release(jobId) }
        }
    }

    private suspend fun performDownload(jobId: String): Result {
        val rawOutputPath = inputData.getString(KEY_OUTPUT_PATH) ?: return Result.failure()
        val title = inputData.getString(KEY_TITLE) ?: "Downloading..."

        val entity = withContext(Dispatchers.IO) { db.downloadDao().getById(jobId) }
        val fileName = File(rawOutputPath).name.ifBlank { "media" }
        var ext = entity?.ext?.takeIf { it.isNotBlank() }
            ?: fileName.substringAfterLast('.', "mp4")

        // MediaMuxer só escreve WebM a partir do Android 8; antes, entrega MP4
        if (ext.equals("webm", true) && Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            ext = "mp4"
        }

        val webpageUrl = entity?.url ?: inputData.getString(KEY_URL)
        val downloadUrl = entity?.downloadUrl?.takeIf { it.isNotBlank() }
            ?: inputData.getString(KEY_DOWNLOAD_URL)?.takeIf { it.isNotBlank() }
        val audioUrl = entity?.audioUrl?.takeIf { it.isNotBlank() }
            ?: inputData.getString(KEY_AUDIO_URL)?.takeIf { it.isNotBlank() }

        if (downloadUrl.isNullOrBlank()) {
            return failJob(jobId, "No stream URL available. Extract the media again.")
        }

        val settings = runCatching { settingsRepository.observe().first() }.getOrNull()
        val notificationsEnabled = settings?.notificationsEnabled ?: true
        val preferredFolder = settings?.downloadDirectory

        val notificationId = notificationIdFor(jobId)
        createNotificationChannel()
        // O serviço em primeiro plano é exigência do sistema para tarefas longas;
        // a preferência do usuário controla os avisos visíveis.
        setForeground(buildForegroundInfo(notificationId, title, 0, indeterminate = true))

        // Parcial em filesDir (persistente): permite retomar depois de uma falha
        val workDir = File(context.filesDir, "partial/$jobId").also { it.mkdirs() }
        var mergeWarning: String? = null

        return try {
            updateEntity(jobId) { it.copy(status = "downloading", speed = null, error = null) }

            val videoFile = File(workDir, "video.$ext")
            val downloadedVideo = File(
                engine.download(downloadUrl, videoFile.absolutePath, webpageUrl) { progress ->
                    reportProgress(jobId, title, progress, notificationId, notificationsEnabled)
                }
            )

            val finalMedia = if (!audioUrl.isNullOrBlank()) {
                updateEntity(jobId) { it.copy(status = "processing", speed = "Merging") }
                setForeground(
                    buildForegroundInfo(notificationId, "Merging audio…", 95, indeterminate = false)
                )

                val audioFile = File(workDir, "audio.tmp")
                engine.download(audioUrl, audioFile.absolutePath, webpageUrl) { progress ->
                    val scaled = 50 + (progress.progress / 2)
                    reportProgress(
                        jobId,
                        title,
                        progress.copy(
                            progress = scaled.coerceAtMost(95),
                            speed = "Audio " + progress.speed
                        ),
                        notificationId,
                        notificationsEnabled
                    )
                }

                val merged = File(workDir, "merged.$ext")
                val mergedOk = runCatching {
                    MediaMerger.merge(downloadedVideo, audioFile, merged, ext)
                }.isSuccess
                runCatching { audioFile.delete() }

                if (mergedOk && merged.exists() && merged.length() > 2048L) {
                    runCatching { downloadedVideo.delete() }
                    merged
                } else {
                    // Plano B: salva o vídeo sem áudio em vez de perder os dois arquivos
                    mergeWarning = "Saved without audio — the video and audio tracks could not be merged."
                    runCatching { merged.delete() }
                    downloadedVideo
                }
            } else {
                downloadedVideo
            }

            val sizeBytes = if (finalMedia.exists()) finalMedia.length() else 0L
            val finalUri = MediaStorePublisher.publish(
                context,
                finalMedia,
                fileName,
                ext,
                preferredFolder
            )

            runCatching { workDir.deleteRecursively() }

            withContext(Dispatchers.IO) {
                db.downloadDao().getById(jobId)?.let { saved ->
                    db.downloadDao().update(
                        saved.copy(
                            status = "completed",
                            progress = 100,
                            speed = null,
                            error = mergeWarning,
                            outputPath = finalUri,
                            completedAt = System.currentTimeMillis()
                        )
                    )
                    historyRepository.insert(
                        HistoryEntity(
                            id = saved.id,
                            title = saved.title,
                            sourceName = saved.sourceName,
                            url = saved.url,
                            formatId = saved.formatId,
                            ext = ext,
                            quality = saved.quality,
                            outputPath = finalUri,
                            completedAt = System.currentTimeMillis(),
                            fileSize = sizeBytes
                        )
                    )
                }
            }

            if (notificationsEnabled) showCompletionNotification(title, notificationId)
            Result.success(workDataOf(KEY_OUTPUT to finalUri))
        } catch (e: CancellationException) {
            runCatching { workDir.deleteRecursively() }
            throw e
        } catch (e: Exception) {
            // Mantém o workDir: o próximo Retry continua de onde parou
            failJob(jobId, friendlyMessage(e))
        }
    }

    private suspend fun updateEntity(jobId: String, block: (com.mediaflow.data.local.entity.DownloadEntity) -> com.mediaflow.data.local.entity.DownloadEntity) {
        withContext(Dispatchers.IO) {
            db.downloadDao().getById(jobId)?.let { db.downloadDao().update(block(it)) }
        }
    }

    private suspend fun reportProgress(
        jobId: String,
        title: String,
        progress: DownloadProgress,
        notificationId: Int,
        notificationsEnabled: Boolean
    ) {
        updateEntity(jobId) {
            it.copy(
                progress = progress.progress,
                speed = progress.speed,
                downloadedBytes = progress.downloadedBytes,
                totalBytes = progress.totalBytes,
                status = "downloading"
            )
        }
        if (notificationsEnabled) {
            notifyProgress(title, progress.progress, notificationId)
        }
    }

    private suspend fun failJob(jobId: String, message: String): Result {
        updateEntity(jobId) { it.copy(status = "failed", error = message) }
        return Result.failure(workDataOf("error" to message))
    }

    private fun friendlyMessage(e: Exception): String {
        val raw = e.message?.trim().orEmpty()
        return when {
            raw.isEmpty() -> "Download failed."
            raw.contains("ENOSPC", true) || raw.contains("No space", true) ->
                "Not enough free space on the device."
            raw.contains("Failed to connect", true) || raw.contains("timeout", true) ->
                "Network error. Check the connection and retry."
            else -> raw
        }
    }

    private fun notificationIdFor(jobId: String): Int =
        NOTIFICATION_ID_BASE + (jobId.hashCode() and 0x00FFFFFF)

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Downloads",
                NotificationManager.IMPORTANCE_LOW
            ).apply { description = "MediaFlow download progress" }
            val manager = context.getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(channel)
        }
    }

    private fun buildForegroundInfo(
        notificationId: Int,
        title: String,
        progress: Int,
        indeterminate: Boolean
    ): ForegroundInfo {
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setContentTitle(title)
            .setContentText(if (indeterminate) "Starting…" else "$progress%")
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setProgress(100, progress, indeterminate)
            .setOngoing(true)
            .setSilent(true)
            .build()
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ForegroundInfo(
                notificationId,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            )
        } else {
            ForegroundInfo(notificationId, notification)
        }
    }

    /** Atualiza só a notificação — chamar `setForeground` a cada 500 ms é caro. */
    private fun notifyProgress(title: String, progress: Int, notificationId: Int) {
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setContentTitle(title)
            .setContentText("$progress%")
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setProgress(100, progress, false)
            .setOngoing(true)
            .setSilent(true)
            .setOnlyAlertOnce(true)
            .build()
        runCatching {
            NotificationManagerCompat.from(context).notify(notificationId, notification)
        }
    }

    private fun showCompletionNotification(title: String, notificationId: Int) {
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setContentTitle("Download complete")
            .setContentText(title)
            .setSmallIcon(android.R.drawable.stat_sys_download_done)
            .setAutoCancel(true)
            .build()
        runCatching {
            NotificationManagerCompat.from(context).notify(notificationId, notification)
        }
    }
}
