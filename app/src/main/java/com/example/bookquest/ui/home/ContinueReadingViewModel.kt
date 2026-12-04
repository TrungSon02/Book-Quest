package com.example.bookquest.ui.home

import android.app.Application
import android.content.Context
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import data.AppDatabase
import data.entity.ReadingProgressWithBook
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class ContinueReadingViewModel(
    application: Application,
    private val userId: Long?
) : AndroidViewModel(application) {

    private val readingDao = AppDatabase.get(application).readingDao()

    // No user means nothing to continue
    private val source: Flow<List<ReadingProgressWithBook>> =
        if (userId == null) {
            flowOf(emptyList())
        } else {
            readingDao.observeContinueReading(userId)
        }

    // Most recently read first. The section stays hidden while this is empty.
    val items: StateFlow<List<ReadingProgressWithBook>> = source
        .catch { error ->
            // TODO (error handling step): show a message instead of hiding the section
            Log.e("ContinueReadingVM", "Could not load reading progress", error)
            emit(emptyList())
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    // Set when removing saved progress fails, so the screen can show a message
    private val _removeError = MutableStateFlow<String?>(null)
    val removeError: StateFlow<String?> = _removeError.asStateFlow()

    fun clearProgress(bookId: Long) {
        val currentUserId = userId ?: return
        _removeError.value = null

        viewModelScope.launch {
            try {
                readingDao.deleteReadingProgress(currentUserId, bookId)
            } catch (error: Exception) {
                if (error is CancellationException) throw error

                // The entry was not deleted, so it stays in the list (UC-005)
                Log.e("ContinueReadingVM", "Could not remove reading progress", error)
                _removeError.value = "Could not remove saved progress. Please try again."
            }
        }
    }

    companion object {
        fun factory(context: Context, userId: Long?) = viewModelFactory {
            initializer {
                ContinueReadingViewModel(
                    application = context.applicationContext as Application,
                    userId = userId
                )
            }
        }
    }
}