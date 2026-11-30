package com.mediaflow.data.repository

import com.mediaflow.data.engine.NewPipeExtractorEngine
import com.mediaflow.domain.model.MediaInfo
import com.mediaflow.domain.repository.MediaRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class MediaRepositoryImpl(
    private val engine: NewPipeExtractorEngine
) : MediaRepository {

    override suspend fun extractMediaInfo(url: String): MediaInfo =
        withContext(Dispatchers.IO) { engine.extract(url) }
}
