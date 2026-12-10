package com.example.bookquest.ui.settings

import android.app.Application
import android.content.Context
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import data.AppDatabase
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn

class ReadingStatisticsViewModel(
    application: Application,
    private val userId: Long
) : AndroidViewModel(application) {
    private val retryCount = MutableStateFlow(0L)
    private val activityRetryCount = MutableStateFlow(0L)

    @OptIn(ExperimentalCoroutinesApi::class)
    val state: StateFlow<ReadingStatisticsState> = retryCount
        .flatMapLatest {
            observeStatisticsState(
                source = { AppDatabase.get(application).readingStatisticsDao()
                    .observeReadingStatistics(userId) },
                reportError = { Log.e("ReadingStatisticsVM", "Could not load statistics", it) }
            )
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(
                stopTimeoutMillis = 5_000,
                replayExpirationMillis = 0
            ),
            initialValue = ReadingStatisticsState.Loading
        )

    fun retry() {
        retryCount.value += 1L
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    val weeklyState: StateFlow<WeeklyActivityState> = activityRetryCount
        .flatMapLatest {
            observeWeeklyActivityState(
                timezoneSource = { AppDatabase.get(getApplication<Application>())
                    .readingStatisticsDao().observeActivityTimezone(userId) },
                qualifiedDays = { start, end -> AppDatabase.get(getApplication<Application>())
                    .readingStatisticsDao().observeQualifiedDays(userId, start, end) },
                reportError = { Log.e("ReadingStatisticsVM", "Could not load weekly activity", it) }
            )
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(
                stopTimeoutMillis = 0,
                replayExpirationMillis = 0
            ),
            initialValue = WeeklyActivityState.Loading
        )

    fun retryWeeklyActivity() {
        activityRetryCount.value += 1L
    }

    companion object {
        fun factory(context: Context, userId: Long) = viewModelFactory {
            initializer {
                ReadingStatisticsViewModel(context.applicationContext as Application, userId)
            }
        }
    }
}
