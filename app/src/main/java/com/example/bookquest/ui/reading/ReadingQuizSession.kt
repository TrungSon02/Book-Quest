package com.example.bookquest.ui.reading

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

internal data class GeneratedQuiz(val id: String, val question: ReadingQuestion)
internal sealed interface PendingQuiz {
    data class Loading(val passage: String) : PendingQuiz
    data class Failed(val passage: String) : PendingQuiz
    data class Ready(val quiz: GeneratedQuiz) : PendingQuiz
}

internal class ReadingQuizSession(
    private val scope: CoroutineScope,
    private val generate: suspend (String) -> GeneratedQuiz
) {
    var pending by mutableStateOf<PendingQuiz?>(null)
        private set
    var showing by mutableStateOf(false)
        private set
    private var submitted = false
    private var job: Job? = null
    private val buffer = mutableListOf<String>()
    private var words = 0
    private var lastChapter = -1
    private var endRead = 0

    fun qualify(chapter: Int, source: String, start: Int, end: Int) {
        val from = if (lastChapter == chapter) maxOf(start, endRead) else start
        if (from >= end) return
        val extra = source.substring(from, end).trim()
        lastChapter = chapter
        endRead = end
        if (extra.isBlank()) return
        buffer += extra
        words += extra.split(Regex("\\s+")).size
        startIfReady()
    }

    fun alreadyRead(chapter: Int, end: Int) = chapter == lastChapter && end <= endRead

    fun discardUnreadChain() {
        buffer.clear()
        words = 0
    }

    private fun startIfReady() {
        if (pending != null || words < 200) return
        val passage = buffer.joinToString("\n\n")
        discardUnreadChain()
        send(passage)
    }

    private fun send(passage: String) {
        val request = PendingQuiz.Loading(passage)
        pending = request
        job = scope.launch {
            val result = try {
                PendingQuiz.Ready(generate(passage))
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (error: Exception) {
                PendingQuiz.Failed(passage)
            }
            if (pending === request) pending = result
        }
    }

    fun retry() {
        val failed = pending as? PendingQuiz.Failed ?: return
        send(failed.passage)
    }

    fun openOnNext(): Boolean {
        if (pending !is PendingQuiz.Ready) return false
        showing = true
        return true
    }

    fun answer(correct: Boolean, notify: (String, Boolean) -> Unit) {
        val quiz = (pending as? PendingQuiz.Ready)?.quiz ?: return
        if (!showing || submitted) return
        submitted = true
        notify(quiz.id, correct)
    }

    fun finish(): Boolean {
        if (!showing || !submitted) return false
        showing = false
        submitted = false
        pending = null
        startIfReady()
        return true
    }

    fun reset() {
        job?.cancel()
        pending = null
        showing = false
        submitted = false
        lastChapter = -1
        endRead = 0
        discardUnreadChain()
    }

    companion object {
        fun minimumMillis(words: Int) = maxOf(3000L, words * 100L)
    }
}

internal class BookQuizViewModel : ViewModel() {
    val session = ReadingQuizSession(viewModelScope, QuizApi::generate)
}
