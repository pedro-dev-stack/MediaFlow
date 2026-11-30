package com.mediaflow.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.mediaflow.data.local.converter.Converters
import com.mediaflow.data.local.dao.DownloadDao
import com.mediaflow.data.local.dao.HistoryDao
import com.mediaflow.data.local.dao.MediaDao
import com.mediaflow.data.local.dao.SettingsDao
import com.mediaflow.data.local.entity.DownloadEntity
import com.mediaflow.data.local.entity.HistoryEntity
import com.mediaflow.data.local.entity.MediaEntity
import com.mediaflow.data.local.entity.SettingsEntity

@Database(
    entities = [
        DownloadEntity::class,
        HistoryEntity::class,
        MediaEntity::class,
        SettingsEntity::class
    ],
    version = 2,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun downloadDao(): DownloadDao
    abstract fun historyDao(): HistoryDao
    abstract fun mediaDao(): MediaDao
    abstract fun settingsDao(): SettingsDao
}