package com.mediaflow.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.mediaflow.data.local.entity.DownloadEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface DownloadDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(download: DownloadEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(downloads: List<DownloadEntity>)

    @Update
    suspend fun update(download: DownloadEntity)

    @Update
    suspend fun updateAll(downloads: List<DownloadEntity>)

    @Query("SELECT * FROM downloads WHERE id = :id")
    suspend fun getById(id: String): DownloadEntity?

    @Query("SELECT * FROM downloads WHERE id = :id")
    fun observeById(id: String): Flow<DownloadEntity?>

    @Query("SELECT * FROM downloads ORDER BY createdAt DESC")
    suspend fun getAll(): List<DownloadEntity>

    @Query("SELECT * FROM downloads ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<DownloadEntity>>

    @Query("SELECT * FROM downloads WHERE status IN ('pending', 'downloading', 'processing') ORDER BY createdAt DESC")
    suspend fun getActive(): List<DownloadEntity>

    @Query("SELECT * FROM downloads WHERE status IN ('pending', 'downloading', 'processing') ORDER BY createdAt DESC")
    fun observeActive(): Flow<List<DownloadEntity>>

    @Query("SELECT * FROM downloads WHERE status IN ('completed', 'failed', 'cancelled') ORDER BY createdAt DESC")
    suspend fun getFinished(): List<DownloadEntity>

    /** Quantos jobs ocupam uma vaga da fila agora. */
    @Query("SELECT COUNT(*) FROM downloads WHERE enqueued = 1 AND status IN ('pending', 'downloading', 'processing')")
    suspend fun countEnqueued(): Int

    /** Próximo da fila que ainda não tem worker. */
    @Query("SELECT * FROM downloads WHERE enqueued = 0 AND status = 'pending' ORDER BY createdAt ASC LIMIT 1")
    suspend fun nextPending(): DownloadEntity?

    @Query("UPDATE downloads SET enqueued = :enqueued WHERE id = :id")
    suspend fun markEnqueued(id: String, enqueued: Boolean)

    @Query("DELETE FROM downloads WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM downloads WHERE status IN ('completed', 'failed', 'cancelled')")
    suspend fun clearFinished()

    @Query("DELETE FROM downloads")
    suspend fun clearAll()
}