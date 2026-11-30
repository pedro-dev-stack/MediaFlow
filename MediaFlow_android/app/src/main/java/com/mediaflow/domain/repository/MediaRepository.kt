package com.mediaflow.domain.repository

import com.mediaflow.domain.model.MediaInfo

interface MediaRepository {
    suspend fun extractMediaInfo(url: String): MediaInfo
}
