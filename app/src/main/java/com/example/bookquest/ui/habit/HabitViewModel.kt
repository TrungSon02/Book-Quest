package com.example.bookquest.ui.habit

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.room.withTransaction
import data.AppDatabase
import data.HabitDayStore
import data.HabitRepository
import data.HabitUiState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

class HabitViewModel(application: Application) : AndroidViewModel(application) {

    private val repository: HabitRepository = AppDatabase.get(application).let { database ->
        HabitRepository(
            database.userDao(),
            database.habitDao(),
            database.rewardDao(),
            HabitDayStore(application)
        ) { block -> database.withTransaction { block() } }
    }

    fun observe(userId: Long): Flow<HabitUiState> = repository.observeState(userId)

    fun onAppOpened(userId: Long, notify: (String, Boolean) -> Unit) {
        launchNotices(notify) { repository.onAppOpened(userId) }
    }

    fun onWordsRead(userId: Long, words: Int, notify: (String, Boolean) -> Unit) {
        if (words <= 0) return
        launchNotices(notify) { repository.onWordsRead(userId, words) }
    }

    fun onQuestionAnswered(userId: Long, correct: Boolean, notify: (String, Boolean) -> Unit) {
        if (!correct) return
        launchNotices(notify) { repository.onCorrectAnswer(userId) }
    }

    private fun launchNotices(notify: (String, Boolean) -> Unit, block: suspend () -> List<String>) {
        viewModelScope.launch {
            try {
                block().forEach { notify(it, false) }
            } catch (error: Exception) {
                if (error is CancellationException) throw error

                Log.e("HabitViewModel", "Could not update habit progress", error)
                notify(
                    "Could not save your 21-Day progress. Its streak and coin rewards were not added.",
                    true
                )
            }
        }
    }
}