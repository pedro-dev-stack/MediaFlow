package com.mediaflow.domain.usecase

import com.mediaflow.domain.model.MediaInfo
import com.mediaflow.domain.repository.MediaRepository

class ExtractMediaUseCase(private val repository: MediaRepository) {
    suspend operator fun invoke(url: String): MediaInfo = repository.extractMediaInfo(url)
}
