package com.example.bookquest.ui.settings

import data.WeeklyActivityRules
import data.model.WeeklyReadingActivity
import java.time.Instant
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map

sealed interface WeeklyActivityState {
    data object Loading : WeeklyActivityState
    data class Success(val activity: WeeklyReadingActivity) : WeeklyActivityState
    data object Error : WeeklyActivityState
}

/** Recheck calendar dates while observed, including timezone changes and midnight. */
internal fun activityClock(): Flow<Instant> = flow {
    while (true) {
        emit(Instant.now())
        delay(15_000L)
    }
}

/** Independent error handling keeps the all-time metrics visible if this query fails. */
@OptIn(ExperimentalCoroutinesApi::class)
internal fun observeWeeklyActivityState(
    timezoneSource: () -> Flow<String?>,
    qualifiedDays: (String, String) -> Flow<List<String>>,
    reportError: (Throwable) -> Unit,
    ticks: () -> Flow<Instant> = ::activityClock
): Flow<WeeklyActivityState> = flow<WeeklyActivityState> {
    emit(WeeklyActivityState.Loading)
    emitAll(timezoneSource().distinctUntilChanged().flatMapLatest { zone ->
        val timezone = checkNotNull(zone) { "Reading activity user not found" }
        ticks().map { WeeklyActivityRules.localDate(it, timezone) }
            .distinctUntilChanged()
            .flatMapLatest { today ->
                val start = WeeklyActivityRules.weekStart(today)
                qualifiedDays(start.toString(), start.plusDays(7).toString())
                    .map { dates -> WeeklyActivityState.Success(WeeklyActivityRules.build(today, dates)) }
            }
    })
}.catch { error ->
    if (error is CancellationException) throw error
    reportError(error)
    emit(WeeklyActivityState.Error)
}
