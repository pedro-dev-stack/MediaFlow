package com.mediaflow.domain.model

enum class DownloadStatus {
    PENDING, DOWNLOADING, PROCESSING, COMPLETED, FAILED, CANCELLED
}

data class DownloadJob(
    val id: String,
    val mediaInfo: MediaInfo,
    val format: MediaFormat,
    val outputPath: String,
    val status: DownloadStatus = DownloadStatus.PENDING,
    val progress: Int = 0,
    val speed: String? = null,
    val error: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val completedAt: Long? = null,
    val downloadUrl: String? = null,
    val audioUrl: String? = null
)
