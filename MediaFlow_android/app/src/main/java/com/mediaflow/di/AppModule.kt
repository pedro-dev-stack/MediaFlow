package com.mediaflow.di

import androidx.room.Room
import com.mediaflow.data.engine.DownloadEngine
import com.mediaflow.data.engine.DownloadScheduler
import com.mediaflow.data.engine.NewPipeExtractorEngine
import com.mediaflow.data.engine.OkHttpDownloader
import com.mediaflow.data.local.AppDatabase
import com.mediaflow.data.repository.DownloadRepositoryImpl
import com.mediaflow.data.repository.HistoryRepositoryImpl
import com.mediaflow.data.repository.MediaRepositoryImpl
import com.mediaflow.data.repository.SettingsRepositoryImpl
import com.mediaflow.domain.repository.DownloadRepository
import com.mediaflow.domain.repository.HistoryRepository
import com.mediaflow.domain.repository.MediaRepository
import com.mediaflow.domain.repository.SettingsRepository
import com.mediaflow.domain.usecase.CancelDownloadUseCase
import com.mediaflow.domain.usecase.ClearFinishedDownloadsUseCase
import com.mediaflow.domain.usecase.ClearHistoryUseCase
import com.mediaflow.domain.usecase.ExtractMediaUseCase
import com.mediaflow.domain.usecase.ObserveDownloadsUseCase
import com.mediaflow.domain.usecase.ObserveHistoryUseCase
import com.mediaflow.domain.usecase.ObserveSettingsUseCase
import com.mediaflow.domain.usecase.RemoveDownloadUseCase
import com.mediaflow.domain.usecase.RetryDownloadUseCase
import com.mediaflow.domain.usecase.SaveSettingsUseCase
import com.mediaflow.domain.usecase.StartDownloadUseCase
import com.mediaflow.features.history.HistoryViewModel
import com.mediaflow.features.home.HomeViewModel
import com.mediaflow.features.queue.QueueViewModel
import com.mediaflow.features.settings.SettingsViewModel
import org.koin.android.ext.koin.androidContext
import org.koin.androidx.viewmodel.dsl.viewModel
import org.koin.dsl.module

val appModule = module {

    // Database
    single {
        Room.databaseBuilder(androidContext(), AppDatabase::class.java, "mediaflow.db")
            .addMigrations(AppDatabase.MIGRATION_2_3)
            .build()
    }
    single { get<AppDatabase>().downloadDao() }
    single { get<AppDatabase>().historyDao() }
    single { get<AppDatabase>().mediaDao() }
    single { get<AppDatabase>().settingsDao() }

    // DataStore — Context is already registered by startKoin { androidContext(...) }
    single { androidContext().settingsDataStore }

    // Engines
    single { OkHttpDownloader() }
    single { NewPipeExtractorEngine(get()) }
    single { DownloadEngine(get()) }
    single { DownloadScheduler(androidContext(), get(), get()) }

    // Repositories
    single<MediaRepository> { MediaRepositoryImpl(get()) }
    single<DownloadRepository> { DownloadRepositoryImpl(get()) }
    single<HistoryRepository> { HistoryRepositoryImpl(get()) }
    single<SettingsRepository> { SettingsRepositoryImpl(get()) }

    // Use Cases
    factory { ExtractMediaUseCase(get()) }
    factory { ObserveDownloadsUseCase(get()) }
    factory { StartDownloadUseCase(get(), get()) }
    factory { CancelDownloadUseCase(get(), get()) }
    factory { RetryDownloadUseCase(get(), get()) }
    factory { RemoveDownloadUseCase(get(), androidContext()) }
    factory { ClearFinishedDownloadsUseCase(get()) }
    factory { ObserveHistoryUseCase(get()) }
    factory { ClearHistoryUseCase(get()) }
    factory { ObserveSettingsUseCase(get()) }
    factory { SaveSettingsUseCase(get()) }

    // ViewModels
    viewModel { HomeViewModel(get(), get(), get(), get(), get()) }
    viewModel { QueueViewModel(get(), get(), get(), get(), get()) }
    viewModel { HistoryViewModel(get(), get()) }
    viewModel { SettingsViewModel(get(), get()) }
}
