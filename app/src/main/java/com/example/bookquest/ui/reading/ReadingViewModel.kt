package com.example.bookquest.ui.reading

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import data.AppDatabase
import data.entity.ReadingProgressEntity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

// Where the reader is right now
data class ReadingPosition(
    val chapterIndex: Int,
    val pageIndex: Int,
    val charOffset: Int,
    val textScalePercent: Int
)

class ReadingViewModel(application: Application) : AndroidViewModel(application) {

    private val readingDao = AppDatabase.get(application).readingDao()

    // The same reader visit survives configuration changes. A new visit gets new state.
    private var wordVisit: Pair<String, data.PageReadingTracker>? = null

    internal fun wordTracker(token: String, onCredit: (Int) -> Unit): data.PageReadingTracker {
        wordVisit?.takeIf { it.first == token }?.let { return it.second }
        return data.PageReadingTracker(onCredit).also { wordVisit = token to it }
    }

    internal fun releaseWordTracker(token: String) {
        if (wordVisit?.first == token) wordVisit = null
    }

    fun saveProgress(userId: Long, bookId: Long, position: ReadingPosition, progressPercent: Double) {
        viewModelScope.launch {
            try {
                readingDao.saveReadingProgress(
                    ReadingProgressEntity(
                        userId = userId,
                        bookId = bookId,
                        chapterIndex = position.chapterIndex,
                        pageIndex = position.pageIndex,
                        charOffset = position.charOffset,
                        textScalePercent = position.textScalePercent,
                        progressPercent = progressPercent.coerceIn(0.0, 100.0)
                    )
                )
            } catch (error: Exception) {
                if (error is CancellationException) throw error

                // TODO (error handling step): show a message and retry the save later
                Log.e("ReadingViewModel", "Could not save reading progress", error)
            }
        }
    }
}