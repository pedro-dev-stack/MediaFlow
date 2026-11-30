package com.mediaflow.domain.usecase

import com.mediaflow.data.local.entity.HistoryEntity
import com.mediaflow.domain.model.AppSettings
import com.mediaflow.domain.repository.HistoryRepository
import com.mediaflow.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.Flow

class ObserveHistoryUseCase(private val repository: HistoryRepository) {
    operator fun invoke(): Flow<List<HistoryEntity>> = repository.observeAll()
}

class ClearHistoryUseCase(private val repository: HistoryRepository) {
    suspend operator fun invoke() = repository.clearAll()
}

class ObserveSettingsUseCase(private val repository: SettingsRepository) {
    operator fun invoke(): Flow<AppSettings> = repository.observe()
}

class SaveSettingsUseCase(private val repository: SettingsRepository) {
    suspend operator fun invoke(settings: AppSettings) = repository.save(settings)
}
