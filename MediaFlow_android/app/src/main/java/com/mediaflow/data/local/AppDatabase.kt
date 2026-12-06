package com.mediaflow.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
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
    version = 3,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun downloadDao(): DownloadDao
    abstract fun historyDao(): HistoryDao
    abstract fun mediaDao(): MediaDao
    abstract fun settingsDao(): SettingsDao

    companion object {
        /** v3: coluna `enqueued` (fila real) + jobs travados voltam para a fila. */
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE downloads ADD COLUMN enqueued INTEGER NOT NULL DEFAULT 0"
                )
                db.execSQL(
                    "UPDATE downloads SET status = 'pending' " +
                        "WHERE status IN ('downloading', 'processing')"
                )
            }
        }
    }
}