package com.example.bookquest.ui.settings

import data.model.ReadingStatistics
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map

sealed interface ReadingStatisticsState {
    data object Loading : ReadingStatisticsState
    data class Success(val statistics: ReadingStatistics) : ReadingStatisticsState
    data object Error : ReadingStatisticsState
}

/** Lazily open the data source so initialization errors are handled too. */
internal fun observeStatisticsState(
    source: () -> Flow<ReadingStatistics?>,
    reportError: (Throwable) -> Unit
): Flow<ReadingStatisticsState> = flow<ReadingStatisticsState> {
    emit(ReadingStatisticsState.Loading)
    emitAll(source().map { result ->
        ReadingStatisticsState.Success(checkNotNull(result) { "Reading statistics user not found" })
    })
}.catch { error ->
    if (error is CancellationException) throw error
    reportError(error)
    emit(ReadingStatisticsState.Error)
}
