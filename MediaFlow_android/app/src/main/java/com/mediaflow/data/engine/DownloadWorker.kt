package com.mediaflow.data.engine

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.mediaflow.data.local.AppDatabase
import com.mediaflow.data.repository.HistoryRepositoryImpl
import com.mediaflow.domain.repository.HistoryRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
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
    private val historyRepository: HistoryRepository by lazy {
        HistoryRepositoryImpl(db.historyDao())
    }

    companion object {
        const val KEY_JOB_ID = "job_id"
        const val KEY_URL = "url"
        const val KEY_DOWNLOAD_URL = "download_url"
        const val KEY_AUDIO_URL = "audio_url"
        const val KEY_OUTPUT_PATH = "output_path"
        const val KEY_TITLE = "title"
        const val KEY_OUTPUT = "output_path_result"
        const val CHANNEL_ID = "mediaflow_downloads"
        const val NOTIFICATION_ID = 1001
    }

    override suspend fun doWork(): Result {
        val jobId = inputData.getString(KEY_JOB_ID) ?: return Result.failure()
        val rawOutputPath = inputData.getString(KEY_OUTPUT_PATH) ?: return Result.failure()
        val title = inputData.getString(KEY_TITLE) ?: "Downloading..."

        val entity = withContext(Dispatchers.IO) { db.downloadDao().getById(jobId) }
        val fileName = File(rawOutputPath).name.ifBlank { "media" }
        val ext = entity?.ext?.takeIf { it.isNotBlank() }
            ?: fileName.substringAfterLast('.', "mp4")

        val webpageUrl = entity?.url ?: inputData.getString(KEY_URL)
        val downloadUrl = entity?.downloadUrl?.takeIf { it.isNotBlank() }
            ?: inputData.getString(KEY_DOWNLOAD_URL)?.takeIf { it.isNotBlank() }
        val audioUrl = entity?.audioUrl?.takeIf { it.isNotBlank() }
            ?: inputData.getString(KEY_AUDIO_URL)?.takeIf { it.isNotBlank() }

        if (downloadUrl.isNullOrBlank()) {
            return failJob(jobId, "No stream URL available. Extract the media again.")
        }

        createNotificationChannel()
        setForeground(buildForegroundInfo(title, 0))

        return try {
            withContext(Dispatchers.IO) {
                db.downloadDao().getById(jobId)?.let {
                    db.downloadDao().update(it.copy(status = "downloading"))
                }
            }

            val cacheDir = File(context.cacheDir, "dl_$jobId").also { it.mkdirs() }
            val videoFile = File(cacheDir, "video.$ext")

            val downloadedVideo = File(
                engine.download(downloadUrl, videoFile.absolutePath, webpageUrl) { progress ->
                    reportProgress(jobId, title, progress)
                }
            )

            val finalMedia = if (!audioUrl.isNullOrBlank()) {
                withContext(Dispatchers.IO) {
                    db.downloadDao().getById(jobId)?.let {
                        db.downloadDao().update(it.copy(status = "processing", speed = "Merging"))
                    }
                }
                setForeground(buildForegroundInfo("Merging audio…", 95))
                val audioFile = File(cacheDir, "audio.tmp")
                engine.download(audioUrl, audioFile.absolutePath, webpageUrl) { progress ->
                    val scaled = 50 + (progress.progress / 2)
                    reportProgress(
                        jobId,
                        title,
                        progress.copy(progress = scaled.coerceAtMost(95), speed = "Audio " + progress.speed)
                    )
                }
                val merged = File(cacheDir, "merged.$ext")
                withContext(Dispatchers.IO) {
                    MediaMerger.merge(downloadedVideo, File(audioFile.absolutePath), merged, ext)
                }
                runCatching { downloadedVideo.delete() }
                runCatching { File(audioFile.absolutePath).delete() }
                merged
            } else {
                downloadedVideo
            }

            val finalPath = MediaStorePublisher.publish(context, finalMedia, fileName, ext)
            runCatching { finalMedia.delete() }
            runCatching { cacheDir.deleteRecursively() }

            withContext(Dispatchers.IO) {
                db.downloadDao().getById(jobId)?.let {
                    db.downloadDao().update(
                        it.copy(
                            status = "completed",
                            progress = 100,
                            outputPath = finalPath,
                            completedAt = System.currentTimeMillis()
                        )
                    )
                }
                db.downloadDao().getById(jobId)?.let { saved ->
                    historyRepository.insert(
                        com.mediaflow.data.local.entity.HistoryEntity(
                            id = saved.id,
                            title = saved.title,
                            sourceName = saved.sourceName,
                            url = saved.url,
                            formatId = saved.formatId,
                            ext = saved.ext,
                            quality = saved.quality,
                            outputPath = finalPath,
                            completedAt = System.currentTimeMillis(),
                            fileSize = saved.totalBytes
                        )
                    )
                }
            }

            showCompletionNotification(title)
            Result.success(workDataOf(KEY_OUTPUT to finalPath))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            failJob(jobId, e.message ?: "Download failed")
        }
    }

    private suspend fun reportProgress(jobId: String, title: String, progress: DownloadProgress) {
        withContext(Dispatchers.IO) {
            db.downloadDao().getById(jobId)?.let {
                db.downloadDao().update(
                    it.copy(
                        progress = progress.progress,
                        speed = progress.speed,
                        downloadedBytes = progress.downloadedBytes,
                        totalBytes = progress.totalBytes,
                        status = "downloading"
                    )
                )
            }
        }
        setForeground(buildForegroundInfo(title, progress.progress))
    }

    private suspend fun failJob(jobId: String, message: String): Result {
        withContext(Dispatchers.IO) {
            db.downloadDao().getById(jobId)?.let {
                db.downloadDao().update(it.copy(status = "failed", error = message))
            }
        }
        return Result.failure(workDataOf("error" to message))
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID, "Downloads",
                NotificationManager.IMPORTANCE_LOW
            ).apply { description = "MediaFlow download progress" }
            val manager = context.getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(channel)
        }
    }

    private fun buildForegroundInfo(title: String, progress: Int): ForegroundInfo {
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setContentTitle(title)
            .setContentText("$progress%")
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setProgress(100, progress, progress == 0)
            .setOngoing(true)
            .setSilent(true)
            .build()
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ForegroundInfo(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            )
        } else {
            ForegroundInfo(NOTIFICATION_ID, notification)
        }
    }

    private fun showCompletionNotification(title: String) {
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setContentTitle("Download complete")
            .setContentText(title)
            .setSmallIcon(android.R.drawable.stat_sys_download_done)
            .setAutoCancel(true)
            .build()
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.notify(NOTIFICATION_ID + 1, notification)
    }
}
