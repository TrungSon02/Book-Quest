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
    private data class Page(val chapter: Int, val start: Int, val end: Int, val text: String)
    private var first: Page? = null
    private var consumedChapter = -1
    private var consumedEnd = 0

    fun beginPair(chapter: Int, start: Int, end: Int, text: String) {
        first = if (pending == null && (chapter != consumedChapter || start >= consumedEnd))
            Page(chapter, start, end, text) else null
    }

    fun enterPage(chapter: Int, source: String, start: Int, end: Int, eligible: Boolean): Boolean {
        val previous = first ?: return false
        first = null
        if (!eligible || pending != null || end <= start) return false
        val adjacent = when (chapter) {
            previous.chapter -> start >= previous.end && source.substring(previous.end, start).isBlank()
            previous.chapter + 1 -> source.take(start).isBlank()
            else -> false
        }
        if (!adjacent) return false
        consumedChapter = chapter
        consumedEnd = end
        val passage = previous.text.trim() + "\n\n" + source.substring(start, end).trim()
        if (passage.split(Regex("\\s+")).size >= 200) send(passage)
        return true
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
        return true
    }

    fun reset() {
        job?.cancel()
        pending = null
        showing = false
        submitted = false
        consumedChapter = -1
        consumedEnd = 0
        first = null
    }

    companion object {
        fun minimumMillis(words: Int) = data.ReadingTimeRules.minimumMillis(words)
    }
}

internal class BookQuizViewModel : ViewModel() {
    val session = ReadingQuizSession(viewModelScope, QuizApi::generate)
}
