package com.mediaflow.domain.model

import kotlinx.serialization.Serializable

@Serializable
data class MediaFormat(
    val formatId: String,
    val quality: String,
    val ext: String,
    val filesize: Long? = null,
    val vcodec: String? = null,
    val acodec: String? = null,
    val formatNote: String? = null,
    val downloadUrl: String? = null,
    val audioUrl: String? = null,
    val isVideoOnly: Boolean = false,
    val bitrateKbps: Int? = null
)

@Serializable
data class MediaInfo(
    val id: String,
    val webpageUrl: String,
    val title: String,
    val thumbnail: String? = null,
    val duration: Long? = null,
    val sourceName: String,
    val formats: List<MediaFormat>,
    val extractDate: Long = System.currentTimeMillis()
)
