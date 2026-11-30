package com.mediaflow.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

@Entity(tableName = "history")
@Serializable
data class HistoryEntity(
    @PrimaryKey val id: String,
    val title: String,
    val sourceName: String,
    val url: String,
    val formatId: String,
    val ext: String,
    val quality: String,
    val outputPath: String,
    val completedAt: Long,
    val fileSize: Long
)