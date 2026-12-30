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

internal class ReadingQuizSession(
    private val scope: CoroutineScope,
    private val waitBeforeRetry: suspend (Long) -> Unit,
    private val generate: suspend (String) -> GeneratedQuiz
) {
    constructor(scope: CoroutineScope, generate: suspend (String) -> GeneratedQuiz) :
        this(scope, { delay(it) }, generate)

    private val read = BookCoverage()
    private val reserved = BookCoverage()
    private class Segment(val passage: String) {
        var job: Job? = null
        var backoffMillis = 5_000L
    }

    private val unfinished = mutableSetOf<Segment>()
    private val generator = Mutex()
    private var active = true
    private val questions = mutableStateListOf<GeneratedQuiz>()
    val ready: GeneratedQuiz? get() = questions.firstOrNull()
    var showing by mutableStateOf(false)
        private set
    private var submitted = false

    // Called once the reader has actually displayed this page for READ_MILLIS in the foreground.
    // Lookahead is evaluated synchronously and no layout/Activity references escape this call.
    fun pageRead(
        chapter: Int,
        page: DynamicPageSlice,
        source: (Int) -> String,
        following: () -> Sequence<Pair<Int, DynamicPageSlice>>
    ) {
        if (!active || page.wordCount == 0) return
        val visible = ChapterSpan(chapter, page.startCharOffset, page.endCharOffset)
        val newlyRead = read.uncovered(visible)
        if (newlyRead.isEmpty()) return
        read.record(visible)

        val passage = mutableListOf<ChapterSpan>()
        fun append(span: ChapterSpan) {
            val last = passage.lastOrNull()
            val text = source(span.chapter)
            if (last != null && last.chapter == span.chapter && last.end <= span.start &&
                (last.end until span.start).all { text[it].isWhitespace() }) {
                passage[passage.lastIndex] = last.copy(end = span.end)
            } else {
                passage += span
            }
        }

        for (range in newlyRead) {
            for (part in reserved.uncovered(range)) {
                if (source(chapter).substring(part.start, part.end).isNotBlank()) append(part)
            }
        }
        if (passage.isEmpty()) return

        var aheadWords = 0
        var lastAhead: ChapterSpan? = null
        for ((nextChapter, nextPage) in following()) {
            val pageRange = ChapterSpan(nextChapter, nextPage.startCharOffset, nextPage.endCharOffset)
            for (part in reserved.uncovered(pageRange)) {
                val text = source(nextChapter)
                var insideWord = lastAhead?.let {
                    it.chapter == nextChapter && it.end == part.start && !text[it.end - 1].isWhitespace()
                } ?: false
                for (offset in part.start until part.end) {
                    val word = !text[offset].isWhitespace()
                    if (word && !insideWord) aheadWords++
                    insideWord = word
                }
                append(part)
                lastAhead = part
            }
            if (aheadWords >= 200) break
        }

        val text = passage.joinToString("\n\n") { source(it.chapter).substring(it.start, it.end).trim() }
        passage.forEach(reserved::record)
        val segment = Segment(text)
        unfinished += segment
        start(segment)
    }

    private fun start(segment: Segment) {
        segment.job = scope.launch {
            while (true) {
                val quiz = try {
                    generator.withLock {
                        ensureActive()
                        if (!active) throw CancellationException("Reader closed")
                        generate(segment.passage)
                    }
                } catch (cancel: CancellationException) {
                    throw cancel
                } catch (_: Exception) {
                    ensureActive()
                    val backoff = segment.backoffMillis
                    segment.backoffMillis = minOf(backoff * 2, 300_000L)
                    // Other qualified pages can reserve and generate their own segment during backoff.
                    waitBeforeRetry(backoff)
                    continue
                }
                ensureActive()
                unfinished.remove(segment)
                questions += quiz
                return@launch
            }
        }
    }

    fun openOnNext(): Boolean {
        if (!active || ready == null) return false
        showing = true
        return true
    }

    fun answer(correct: Boolean, notify: (String, Boolean) -> Unit) {
        val quiz = ready ?: return
        if (!showing || submitted) return
        submitted = true
        notify(quiz.id, correct)
    }

    fun finish(): Boolean {
        if (!showing || !submitted) return false
        questions.removeAt(0)
        showing = false
        submitted = false
        return true
    }

    fun stop() {
        if (!active) return
        active = false
        unfinished.forEach { it.job?.cancel() }
        if (submitted) finish()
        showing = false
    }

    fun resume() {
        if (active) return
        active = true
        unfinished.toList().forEach(::start)
    }

    companion object {
        const val READ_MILLIS = data.ReadingTimeRules.MIN_PAGE_MILLIS
    }
}

internal class BookQuizViewModel : ViewModel() {
    val session = ReadingQuizSession(viewModelScope, QuizApi::generate)
}
