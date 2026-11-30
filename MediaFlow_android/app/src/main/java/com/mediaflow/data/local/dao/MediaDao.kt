package com.mediaflow.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.mediaflow.data.local.entity.MediaEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface MediaDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(media: MediaEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(mediaList: List<MediaEntity>)

    @Update
    suspend fun update(media: MediaEntity)

    @Query("SELECT * FROM media WHERE id = :id")
    suspend fun getById(id: String): MediaEntity?

    @Query("SELECT * FROM media WHERE id = :id")
    fun observeById(id: String): Flow<MediaEntity?>

    @Query("SELECT * FROM media ORDER BY extractDate DESC")
    suspend fun getAll(): List<MediaEntity>

    @Query("SELECT * FROM media ORDER BY extractDate DESC")
    fun observeAll(): Flow<List<MediaEntity>>

    @Query("DELETE FROM media WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM media")
    suspend fun clearAll()
}