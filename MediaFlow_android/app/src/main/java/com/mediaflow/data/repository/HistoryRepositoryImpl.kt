package com.mediaflow.data.repository

import com.mediaflow.data.local.dao.HistoryDao
import com.mediaflow.data.local.entity.HistoryEntity
import com.mediaflow.domain.repository.HistoryRepository
import kotlinx.coroutines.flow.Flow

class HistoryRepositoryImpl(private val dao: HistoryDao) : HistoryRepository {
    override fun observeAll(): Flow<List<HistoryEntity>> = dao.observeAll()
    override suspend fun insert(entry: HistoryEntity) = dao.insert(entry)
    override suspend fun deleteById(id: String) = dao.deleteById(id)
    override suspend fun clearAll() = dao.clearAll()
}
