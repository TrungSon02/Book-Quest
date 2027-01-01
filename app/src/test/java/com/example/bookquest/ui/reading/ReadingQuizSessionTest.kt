package com.example.bookquest.ui.reading

import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test

class ReadingQuizSessionTest {
    // Each page is its own chapter and has 100 words, so a passage is two pages
    private val pages = (0..5).map { index -> List(100) { "word$index" }.joinToString(" ") }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
    private val calls = mutableListOf<String>()

    private fun slice(i: Int) = DynamicPageSlice(pages[i], 0, pages[i].length, 100)
    private fun passage(vararg index: Int) = index.joinToString("\n\n") { pages[it] }
    private fun quiz(id: String) = GeneratedQuiz(id, ReadingQuestion("Question?", listOf("a", "b", "c", "d"), 0, "a"))
    private fun session() = ReadingQuizSession(scope) { calls += it; quiz(calls.size.toString()) }

    private fun show(s: ReadingQuizSession, i: Int) = s.pageShown(i, slice(i), { pages[it] }) {
        ((i + 1)..pages.lastIndex).asSequence().map { it to slice(it) }
    }

    // Shows a page, waits long enough, then presses Next
    private fun read(s: ReadingQuizSession, i: Int) {
        show(s, i)
        s.pageTimed(i, slice(i), { pages[it] }, false)
        s.leave(i, slice(i)) { pages[it] }
    }

    // Presses Next before the minimum reading time
    private fun skip(s: ReadingQuizSession, i: Int) {
        show(s, i)
        s.leave(i, slice(i)) { pages[it] }
    }

    // AC: UC-007/AC-2
    @Test fun aPassageIsSentOnceAsSoonAsItBegins() {
        val s = session()
        show(s, 0)
        show(s, 0)
        assertEquals(listOf(passage(0, 1)), calls)
    }

    // AC: UC-007/AC-3, UC-007/AC-10
    // AC-partial: UC-007/AC-1, UC-007/AC-6
    @Test fun theQuestionWaitsUntilTheWholePassageIsRead() {
        val s = session()
        read(s, 0)
        assertFalse(s.openOnNext())
        read(s, 1)
        assertTrue(s.openOnNext())
    }

    // AC: UC-007/AC-1
    @Test fun onlyPagesReadForLongEnoughCount() {
        val s = session()
        read(s, 0)
        show(s, 1)
        skip(s, 1)
        assertFalse(s.openOnNext())
        val t = session()
        read(t, 0)
        read(t, 1)
        assertTrue(t.openOnNext())
    }

    // AC: UC-007/AC-4
    @Test fun skippingAnUnreadPageStartsANewPassage() {
        val s = session()
        show(s, 0)
        skip(s, 0)
        show(s, 1)
        assertEquals(listOf(passage(0, 1), passage(1, 2)), calls)
        assertFalse(s.openOnNext())
    }

    // AC: UC-007/AC-11
    @Test fun rereadingKeepsThePassage() {
        val s = session()
        read(s, 0)
        skip(s, 0)
        read(s, 1)
        assertEquals(1, calls.size)
        assertTrue(s.openOnNext())
    }

    // AC: UC-007/AC-12
    @Test fun aCompletedPassageSurvivesALaterSkip() {
        val s = session()
        read(s, 0)
        read(s, 1)
        skip(s, 2)
        assertTrue(s.openOnNext())
        assertEquals("1", s.ready?.id)
    }

    // AC-partial: UC-007/AC-7, UC-007/AC-8
    @Test fun aQuestionCanOnlyBeAnsweredOnce() {
        val s = session()
        read(s, 0)
        read(s, 1)
        assertTrue(s.openOnNext())
        var answers = 0
        s.answer(true) { _, _ -> answers++ }
        s.answer(true) { _, _ -> answers++ }
        assertEquals(1, answers)
        assertTrue(s.finish())
        assertNull(s.ready)
    }

    // AC: UC-007/AC-9
    @Test fun aFailedGenerationRetriesTheSamePassage() = runBlocking {
        val retry = CompletableDeferred<Unit>()
        val s = ReadingQuizSession(scope, { retry.await() }) {
            calls += it
            if (calls.size == 1) error("offline")
            quiz("ok")
        }
        read(s, 0)
        read(s, 1)
        assertNotNull(s.errorMessage)
        assertFalse(s.openOnNext())
        retry.complete(Unit)
        yield()
        assertEquals(listOf(passage(0, 1), passage(0, 1)), calls)
        assertTrue(s.openOnNext())
    }

    // AC-partial: UC-007/AC-2
    @Test fun requestsRunOneAtATime() = runBlocking {
        val first = CompletableDeferred<GeneratedQuiz>()
        val s = ReadingQuizSession(scope) {
            calls += it
            if (calls.size == 1) first.await() else quiz("second")
        }
        read(s, 0)
        read(s, 1)
        show(s, 2)
        assertEquals(1, calls.size)
        first.complete(quiz("first"))
        yield()
        assertEquals(listOf(passage(0, 1), passage(2, 3)), calls)
    }
}
