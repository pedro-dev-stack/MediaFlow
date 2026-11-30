package com.mediaflow.features.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mediaflow.data.local.entity.HistoryEntity
import com.mediaflow.domain.usecase.ClearHistoryUseCase
import com.mediaflow.domain.usecase.ObserveHistoryUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class HistoryViewModel(
    observeHistory: ObserveHistoryUseCase,
    private val clearHistory: ClearHistoryUseCase
) : ViewModel() {

    /** Lista completa (usada para saber se existe histórico). */
    val history: StateFlow<List<HistoryEntity>> = observeHistory()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    /** Lista filtrada pela busca. */
    val visibleHistory: StateFlow<List<HistoryEntity>> = combine(history, _query) { list, q ->
        val term = q.trim()
        if (term.isEmpty()) list
        else list.filter {
            it.title.contains(term, ignoreCase = true) ||
                it.sourceName.contains(term, ignoreCase = true) ||
                it.ext.contains(term, ignoreCase = true)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun onQueryChange(value: String) {
        _query.value = value
    }

    fun clearAll() = viewModelScope.launch {
        clearHistory()
        _query.value = ""
    }
}