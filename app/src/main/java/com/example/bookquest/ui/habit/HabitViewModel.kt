package com.example.bookquest.ui.habit

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import data.AppDatabase
import data.HabitDayStore
import data.HabitRepository
import data.HabitUiState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

class HabitViewModel(application: Application) : AndroidViewModel(application) {

    private val repository: HabitRepository = AppDatabase.get(application).let { database ->
        HabitRepository(database.userDao(), database.habitDao(), HabitDayStore(application))
    }

    fun observe(userId: Long): Flow<HabitUiState> = repository.observeState(userId)

    fun onAppOpened(userId: Long, notify: (String) -> Unit) {
        launchNotices(notify) { repository.onAppOpened(userId) }
    }

    fun onWordsRead(userId: Long, words: Int, notify: (String) -> Unit) {
        if (words <= 0) return
        launchNotices(notify) { repository.onWordsRead(userId, words) }
    }

    fun onQuestionAnswered(userId: Long, correct: Boolean, notify: (String) -> Unit) {
        if (!correct) return
        launchNotices(notify) { repository.onCorrectAnswer(userId) }
    }

    private fun launchNotices(notify: (String) -> Unit, block: suspend () -> List<String>) {
        viewModelScope.launch {
            try {
                block().forEach(notify)
            } catch (error: Exception) {
                if (error is CancellationException) throw error

                Log.e("HabitViewModel", "Could not update habit progress", error)
            }
        }
    }
}