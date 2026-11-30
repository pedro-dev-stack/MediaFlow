package com.mediaflow.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

@Entity(tableName = "media")
@Serializable
data class MediaEntity(
    @PrimaryKey val id: String,
    val webpageUrl: String,
    val title: String,
    val thumbnail: String?,
    val duration: Long?,
    val sourceName: String,
    val formatsJson: String,
    val extractDate: Long
)