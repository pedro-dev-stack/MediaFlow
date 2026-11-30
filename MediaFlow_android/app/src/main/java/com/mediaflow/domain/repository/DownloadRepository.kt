package com.mediaflow.domain.repository

import com.mediaflow.domain.model.DownloadJob
import com.mediaflow.domain.model.DownloadStatus
import kotlinx.coroutines.flow.Flow

interface DownloadRepository {
    fun observeAll(): Flow<List<DownloadJob>>
    suspend fun getById(id: String): DownloadJob?
    suspend fun insert(job: DownloadJob)
    suspend fun updateStatus(id: String, status: DownloadStatus, progress: Int = 0, speed: String? = null, error: String? = null)
    suspend fun updateProgress(id: String, progress: Int, speed: String?)
    suspend fun complete(id: String, outputPath: String)
    suspend fun remove(id: String)
    suspend fun clearFinished()
}
