package com.mediaflow.domain.repository

import com.mediaflow.data.local.entity.HistoryEntity
import kotlinx.coroutines.flow.Flow

interface HistoryRepository {
    fun observeAll(): Flow<List<HistoryEntity>>
    suspend fun insert(entry: HistoryEntity)
    suspend fun deleteById(id: String)
    suspend fun clearAll()
}
