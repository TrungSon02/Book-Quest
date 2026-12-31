package com.example.bookquest.ui.reading

import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test

class ReadingQuizSessionTest {
    private val pages = (0..5).map { index -> List(100) { "word$index" }.joinToString(" ") }
    private fun read(session: ReadingQuizSession, index: Int) {
        fun page(i: Int) = DynamicPageSlice(pages[i], 0, pages[i].length, 100)
        session.pageRead(index, page(index), { pages[it] }) {
            ((index + 1)..pages.lastIndex).asSequence().map { it to page(it) }
        }
    }
    private fun quiz(id: String) = GeneratedQuiz(id, ReadingQuestion("Question?", listOf("a","b","c","d"), 0, "a"))

    @Test fun reflowKeepsOffsetsAndLookaheadIncludesWholeLastPage() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val calls = mutableListOf<String>()
        val first = "Read me."
        val ahead = List(250) { "next" }.joinToString(" ")
        val source = first + " " + ahead
        val session = ReadingQuizSession(scope) { calls += it; quiz("one") }
        try {
            session.pageRead(0, DynamicPageSlice(first, 0, first.length, 2), { source }) {
                sequenceOf(0 to DynamicPageSlice(ahead, first.length + 1, source.length, 250))
            }
            assertEquals(source, calls.single())
            session.pageRead(0, DynamicPageSlice(source, 0, source.length, 252), { source }) { emptySequence() }
            assertEquals(1, calls.size)
        } finally { scope.cancel() }
    }

    // AC-partial: UC-007/AC-9
    @Test fun failedSegmentRetriesWhileNewProgressGetsItsOwnQuestion() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val retry = CompletableDeferred<Unit>()
        val calls = mutableListOf<String>()
        val session = ReadingQuizSession(scope, { retry.await() }) {
            calls += it
            if (calls.size == 1) error("offline")
            quiz(calls.size.toString())
        }
        try {
            read(session, 0)
            assertEquals(pages.take(3).joinToString("\n\n"), calls.single())
            read(session, 0)
            read(session, 1)
            read(session, 2)
            assertEquals(1, calls.size)
            read(session, 3)
            assertEquals(pages.drop(3).joinToString("\n\n"), calls[1])
            retry.complete(Unit)
            yield()
            assertEquals(3, calls.size)
            assertEquals(calls[0], calls[2])
            read(session, 0)
            read(session, 3)
            assertEquals(3, calls.size)
        } finally { scope.cancel() }
    }

    // AC-partial: UC-007/AC-6, UC-007/AC-9
    @Test fun stopCancelsRetryAndResumeRetainsCoveredPages() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        var calls = 0
        val retry = CompletableDeferred<Unit>()
        val session = ReadingQuizSession(scope, { retry.await() }) {
            calls++
            if (calls == 1) error("offline")
            quiz("tail")
        }
        try {
            read(session, 5)
            session.stop()
            retry.complete(Unit)
            yield()
            assertEquals(1, calls)
            session.resume()
            assertEquals(2, calls)
            read(session, 5)
            assertEquals(2, calls)
            assertTrue(session.openOnNext())
            var answers = 0
            repeat(2) { session.answer(true) { _, _ -> answers++ } }
            assertEquals(1, answers)
            assertTrue(session.finish())
            assertNull(session.ready)
        } finally { scope.cancel() }
    }

    // AC-partial: UC-007/AC-2
    @Test fun bookSwitchDiscardsLateResultsAndRequestsAreSerialized() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val result = CompletableDeferred<GeneratedQuiz>()
        var calls = 0
        val old = ReadingQuizSession(scope) { calls++; result.await() }
        try {
            read(old, 0)
            read(old, 3)
            assertEquals(1, calls)
            old.stop()
            val next = ReadingQuizSession(scope) { quiz("new-book") }
            read(next, 5)
            result.complete(quiz("old-book"))
            yield()
            assertNull(old.ready)
            assertEquals("new-book", next.ready?.id)
            assertEquals(1, calls)
        } finally { scope.cancel() }
    }
}
