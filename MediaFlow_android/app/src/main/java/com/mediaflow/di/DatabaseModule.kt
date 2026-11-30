package com.mediaflow.di

import android.content.Context
import androidx.room.Room
import com.mediaflow.data.local.AppDatabase
import com.mediaflow.data.local.dao.DownloadDao
import com.mediaflow.data.local.dao.HistoryDao
import com.mediaflow.data.local.dao.MediaDao
import com.mediaflow.data.local.dao.SettingsDao

object DatabaseModule {

    fun provideDatabase(context: Context): AppDatabase {
        return Room.databaseBuilder(
            context,
            AppDatabase::class.java,
            "mediaflow.db"
        ).build()
    }

    fun provideDownloadDao(database: AppDatabase): DownloadDao = database.downloadDao()

    fun provideHistoryDao(database: AppDatabase): HistoryDao = database.historyDao()

    fun provideMediaDao(database: AppDatabase): MediaDao = database.mediaDao()

    fun provideSettingsDao(database: AppDatabase): SettingsDao = database.settingsDao()
}