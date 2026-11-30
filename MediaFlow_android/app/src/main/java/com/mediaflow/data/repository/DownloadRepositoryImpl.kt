package com.mediaflow.data.repository

import com.mediaflow.data.local.dao.DownloadDao
import com.mediaflow.data.local.entity.DownloadEntity
import com.mediaflow.domain.model.DownloadJob
import com.mediaflow.domain.model.DownloadStatus
import com.mediaflow.domain.model.MediaFormat
import com.mediaflow.domain.model.MediaInfo
import com.mediaflow.domain.repository.DownloadRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class DownloadRepositoryImpl(private val dao: DownloadDao) : DownloadRepository {

    private val json = Json { ignoreUnknownKeys = true }

    override fun observeAll(): Flow<List<DownloadJob>> =
        dao.observeAll().map { list -> list.map { it.toDomain() } }

    override suspend fun getById(id: String): DownloadJob? =
        dao.getById(id)?.toDomain()

    override suspend fun insert(job: DownloadJob) =
        dao.insert(job.toEntity())

    override suspend fun updateStatus(id: String, status: DownloadStatus, progress: Int, speed: String?, error: String?) {
        val entity = dao.getById(id) ?: return
        dao.update(entity.copy(status = status.name.lowercase(), progress = progress, speed = speed, error = error))
    }

    override suspend fun updateProgress(id: String, progress: Int, speed: String?) {
        val entity = dao.getById(id) ?: return
        dao.update(entity.copy(progress = progress, speed = speed, status = "downloading"))
    }

    override suspend fun complete(id: String, outputPath: String) {
        val entity = dao.getById(id) ?: return
        dao.update(entity.copy(status = "completed", progress = 100, outputPath = outputPath, completedAt = System.currentTimeMillis()))
    }

    override suspend fun remove(id: String) = dao.deleteById(id)

    override suspend fun clearFinished() = dao.clearFinished()

    private fun DownloadEntity.toDomain(): DownloadJob {
        val mediaInfo = mediaInfoJson?.let {
            runCatching { json.decodeFromString<MediaInfo>(it) }.getOrNull()
        } ?: MediaInfo(
            id = mediaId, webpageUrl = url, title = title,
            sourceName = sourceName, formats = emptyList()
        )
        val format = MediaFormat(
            formatId = formatId,
            quality = quality,
            ext = ext,
            downloadUrl = downloadUrl,
            audioUrl = audioUrl
        )
        return DownloadJob(
            id = id, mediaInfo = mediaInfo, format = format,
            outputPath = outputPath,
            status = runCatching { DownloadStatus.valueOf(status.uppercase()) }.getOrDefault(DownloadStatus.PENDING),
            progress = progress, speed = speed, error = error,
            createdAt = createdAt, completedAt = completedAt,
            downloadUrl = downloadUrl,
            audioUrl = audioUrl
        )
    }

    private fun DownloadJob.toEntity() = DownloadEntity(
        id = id, mediaId = mediaInfo.id, title = mediaInfo.title,
        sourceName = mediaInfo.sourceName, url = mediaInfo.webpageUrl,
        formatId = format.formatId, quality = format.quality, ext = format.ext,
        outputPath = outputPath,
        status = status.name.lowercase(),
        progress = progress, speed = speed,
        downloadedBytes = 0L, totalBytes = 0L,
        error = error, createdAt = createdAt, completedAt = completedAt,
        mediaInfoJson = runCatching { json.encodeToString(mediaInfo) }.getOrNull(),
        downloadUrl = format.downloadUrl ?: downloadUrl,
        audioUrl = format.audioUrl ?: audioUrl
    )
}
