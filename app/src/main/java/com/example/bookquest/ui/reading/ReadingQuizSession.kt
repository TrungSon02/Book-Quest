package com.example.bookquest.ui.reading

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

internal data class GeneratedQuiz(val id: String, val question: ReadingQuestion)

// Offsets refer to the original chapter string. A zoom or rotation may change page numbers.
private data class ChapterSpan(val chapter: Int, val start: Int, val end: Int)

private class BookCoverage {
    private val chapters = mutableMapOf<Int, MutableList<ChapterSpan>>()

    fun uncovered(page: ChapterSpan): List<ChapterSpan> = buildList {
        var cursor = page.start
        for (covered in chapters[page.chapter].orEmpty()) {
            if (covered.end <= cursor) continue
            if (covered.start >= page.end) break
            if (cursor < covered.start) add(page.copy(start = cursor, end = covered.start))
            cursor = covered.end
            if (cursor >= page.end) break
        }
        if (cursor < page.end) add(page.copy(start = cursor))
    }

    // True when every non-blank character of the span has been recorded
    fun covers(span: ChapterSpan, source: (Int) -> String): Boolean =
        uncovered(span).all { source(it.chapter).substring(it.start, it.end).isBlank() }

    fun record(span: ChapterSpan) {
        val ranges = chapters.getOrPut(span.chapter) { mutableListOf() }
        var index = 0
        while (index < ranges.size && ranges[index].end < span.start) index++
        var start = span.start
        var end = span.end
        while (index < ranges.size && ranges[index].start <= end) {
            val old = ranges.removeAt(index)
            start = minOf(start, old.start)
            end = maxOf(end, old.end)
        }
        ranges.add(index, ChapterSpan(span.chapter, start, end))
    }
}

/**
 * UC-007. A passage of at least 200 words is sent to the AI as soon as it begins, and its
 * question is held back until every part of the passage has been validly read.
 */
internal class ReadingQuizSession(
    private val scope: CoroutineScope,
    private val waitBeforeRetry: suspend (Long) -> Unit,
    private val generate: suspend (String) -> GeneratedQuiz
) {
    constructor(scope: CoroutineScope, generate: suspend (String) -> GeneratedQuiz) :
        this(scope, { delay(it) }, generate)

    private class Passage(val spans: List<ChapterSpan>, val text: String) {
        var quiz by mutableStateOf<GeneratedQuiz?>(null)
        var job: Job? = null
        var backoffMillis = 5_000L
        var failureReported = false

        fun overlaps(page: ChapterSpan) = spans.any {
            it.chapter == page.chapter && it.start < page.end && page.start < it.end
        }
    }

    private val timed = BookCoverage() // on screen for the minimum reading time
    private val read = BookCoverage()  // timed AND then advanced from
    private val generator = Mutex()
    private var active = true

    private var unfinished: Passage? = null // at most one passage is being read
    private val completed = mutableStateListOf<Passage>() // fully read, not yet answered
    private var shown by mutableStateOf<Passage?>(null)
    private var submitted = false

    /** The question that is on screen, or the oldest one that may be shown now. */
    val ready: GeneratedQuiz? get() = shown?.quiz ?: completed.firstNotNullOfOrNull { it.quiz }
    val showing: Boolean get() = shown != null

    var errorMessage by mutableStateOf<String?>(null)
        private set

    fun clearError() {
        errorMessage = null
    }

    /** An eligible page is on screen: begin a passage here if none is being read. */
    fun pageShown(
        chapter: Int,
        page: DynamicPageSlice,
        source: (Int) -> String,
        following: () -> Sequence<Pair<Int, DynamicPageSlice>>
    ) {
        if (!active || unfinished != null || page.wordCount == 0) return
        val visible = span(chapter, page)
        if (read.covers(visible, source)) return

        val spans = mutableListOf<ChapterSpan>()
        val text = StringBuilder()
        var words = 0
        fun add(candidate: ChapterSpan) {
            for (part in read.uncovered(candidate)) {
                val content = source(part.chapter).substring(part.start, part.end).trim()
                if (content.isEmpty()) continue
                spans += part
                if (text.isNotEmpty()) text.append("\n\n")
                text.append(content)
                words += content.split(Regex("\\s+")).size
            }
        }

        add(visible)
        if (words < PASSAGE_WORDS) {
            for ((nextChapter, nextPage) in following()) {
                add(span(nextChapter, nextPage))
                if (words >= PASSAGE_WORDS) break
            }
        }
        // Too little left in the book for a question
        if (words < PASSAGE_WORDS) return

        val passage = Passage(spans, text.toString())
        unfinished = passage
        start(passage)
    }

    /** The page has been visible for its minimum reading time in the foreground. */
    fun pageTimed(chapter: Int, page: DynamicPageSlice, source: (Int) -> String, lastPageOfBook: Boolean) {
        if (!active || page.wordCount == 0) return
        timed.record(span(chapter, page))
        // The last page has no Next to press: count it now and ask right here
        if (lastPageOfBook) {
            leave(chapter, page, source)
            openOnNext()
        }
    }

    /** The user is moving forward from an eligible page. Call before openOnNext(). */
    fun leave(chapter: Int, page: DynamicPageSlice, source: (Int) -> String) {
        if (!active || page.wordCount == 0) return
        val left = span(chapter, page)
        if (read.covers(left, source)) return // rereading never resets anything

        val valid = read.uncovered(left).all { timed.covers(it, source) }
        val passage = unfinished
        if (!valid) {
            if (passage?.overlaps(left) == true) discard()
            return
        }
        if (passage != null && !passage.overlaps(left)) {
            // Really reading somewhere else: the next page shown begins a passage there
            discard()
            return
        }
        read.record(left)
        if (passage != null && passage.spans.all { read.covers(it, source) }) {
            completed += passage
            unfinished = null
        }
    }

    /** Jumping to the start of a later chapter skips whatever is still unread before it. */
    fun jumpedAhead(targetChapter: Int, source: (Int) -> String) {
        val skipped = unfinished?.spans?.any {
            it.chapter < targetChapter && !read.covers(it, source)
        } == true
        if (skipped) discard()
    }

    private fun span(chapter: Int, page: DynamicPageSlice) =
        ChapterSpan(chapter, page.startCharOffset, page.endCharOffset)

    // Cancelling the job also cancels the HTTP call (QuizApi)
    private fun discard() {
        unfinished?.job?.cancel()
        unfinished = null
    }

    private fun start(passage: Passage) {
        passage.job = scope.launch {
            while (true) {
                val quiz = try {
                    // One request at a time; waiting passages go in order
                    generator.withLock {
                        ensureActive()
                        if (!active) throw CancellationException("Reader closed")
                        generate(passage.text)
                    }
                } catch (cancel: CancellationException) {
                    throw cancel
                } catch (_: Exception) {
                    ensureActive()
                    if (!passage.failureReported) {
                        passage.failureReported = true
                        errorMessage = "Question failed · will retry"
                    }
                    val backoff = passage.backoffMillis
                    passage.backoffMillis = minOf(backoff * 2, 300_000L)
                    waitBeforeRetry(backoff)
                    continue
                }
                ensureActive()
                passage.quiz = quiz
                return@launch
            }
        }
    }

    fun openOnNext(): Boolean {
        if (!active) return false
        if (shown == null) shown = completed.firstOrNull { it.quiz != null } ?: return false
        return true
    }

    fun answer(correct: Boolean, notify: (String, Boolean) -> Unit) {
        val quiz = shown?.quiz ?: return
        if (submitted) return
        submitted = true
        notify(quiz.id, correct)
    }

    fun finish(): Boolean {
        val passage = shown ?: return false
        if (!submitted) return false
        completed.remove(passage)
        shown = null
        submitted = false
        return true
    }

    // Leaving the reader: keep progress and questions, stop the network calls
    fun stop() {
        if (!active) return
        active = false
        (completed + listOfNotNull(unfinished)).forEach { it.job?.cancel() }
        if (submitted) finish()
        shown = null
    }

    fun resume() {
        if (active) return
        active = true
        (completed + listOfNotNull(unfinished)).filter { it.quiz == null }.forEach(::start)
    }

    companion object {
        const val PASSAGE_WORDS = 200
    }
}

internal class BookQuizViewModel : ViewModel() {
    val session = ReadingQuizSession(viewModelScope, QuizApi::generate)
}
