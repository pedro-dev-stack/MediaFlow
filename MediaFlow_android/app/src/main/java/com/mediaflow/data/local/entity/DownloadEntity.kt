package com.mediaflow.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

@Entity(tableName = "downloads")
@Serializable
data class DownloadEntity(
    @PrimaryKey val id: String,
    val mediaId: String,
    val title: String,
    val sourceName: String,
    val url: String,
    val formatId: String,
    val quality: String,
    val ext: String,
    val outputPath: String,
    val status: String,
    val progress: Int,
    val speed: String?,
    val downloadedBytes: Long,
    val totalBytes: Long,
    val error: String?,
    val createdAt: Long,
    val completedAt: Long?,
    val mediaInfoJson: String?,
    val downloadUrl: String?,
    val audioUrl: String? = null,
    /** true quando existe um WorkRequest para este job (ocupando uma vaga da fila). */
    val enqueued: Boolean = false
)