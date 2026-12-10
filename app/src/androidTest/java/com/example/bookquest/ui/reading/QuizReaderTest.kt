package com.example.bookquest.ui.reading

import androidx.activity.ComponentActivity
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.example.bookquest.ui.theme.BookQuestTheme
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.Assume.assumeTrue
import java.util.concurrent.CopyOnWriteArrayList
import android.os.SystemClock
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

class QuizReaderTest {
    @get:Rule val ui = createAndroidComposeRule<ComponentActivity>()

    @Test fun retryAndNextUseExactlyTheEligiblePages() {
        val first = List(157) { "a" }.joinToString(" ")
        val second = List(159) { "b" }.joinToString(" ")
        val book = ReadingBook("Quiz test", "Long", chapters = listOf(
            ReadingChapter("Preface", listOf("Preface ".repeat(250)), quizEligible = false),
            ReadingChapter("First", listOf(first)), ReadingChapter("Second", listOf(second)),
            ReadingChapter("Third", listOf("Keep reading.")),
            ReadingChapter("Fourth", listOf("The end."))))
        val bridge = androidx.test.platform.app.InstrumentationRegistry.getArguments().getString("quizBridge") == "true"
        val calls = CopyOnWriteArrayList<String>()
        val answers = CopyOnWriteArrayList<String>()
        val ready = CompletableDeferred<GeneratedQuiz>()
        ui.setContent {
            val scope = rememberCoroutineScope()
            val session = remember { ReadingQuizSession(scope) { passage ->
                calls += passage
                if (calls.size == 1) error("Transient failure")
                val local = ready.await()
                if (bridge) QuizApi.generate(passage) else local
            } }
            BookQuestTheme { ReaderContent(book, {}, Modifier, session, onQuizAnswered = { id, correct -> answers += "$id:$correct" }) }
        }
        val next = ui.onNodeWithContentDescription("Next page")
        // Pick the first narrative section even on screens where the preface spans pages.
        ui.onNodeWithText("Preface", substring = false).performClick()
        ui.onNodeWithText("First", substring = false).performClick()
        readCurrentPage(157)
        assertTrue(calls.isEmpty())
        next.performClick()
        ui.waitUntil(4000) { calls.isNotEmpty() }
        assertEquals(first + "\n\n" + second, calls.single())
        ui.onNodeWithText("Quiz unavailable · Retry").performClick()
        ui.waitUntil(5000) { calls.size == 2 }
        assertEquals(calls[0], calls[1])
        ui.onNodeWithText("Preparing question…").assertExists()
        ui.onNodeWithText("159 words on page").assertExists()
        next.performClick()
        ui.onNodeWithText("2 words on page").assertExists()
        ui.onNodeWithText("Keep reading.").assertExists()
        val q = ReadingQuestion("Which letter came second?", listOf("a","b","c","d"), 1, "It was b.")
        ready.complete(GeneratedQuiz("quiz1", q))
        ui.waitUntil(12000) { ui.onAllNodesWithText("Question ready · Next").fetchSemanticsNodes().isNotEmpty() }
        ui.waitForIdle()
        ui.onNodeWithText(q.question).assertDoesNotExist()
        next.performClick()
        ui.onNodeWithText("Check").assertIsNotEnabled()
        ui.onNodeWithText("B. b").performClick()
        ui.onNodeWithText("Check").performClick()
        ui.onNodeWithText("Correct!").assertExists()
        ui.onNodeWithText("Continue Reading").performClick()
        ui.onNodeWithText("The end.").assertExists()
        assertEquals(1, answers.size)
        assertTrue(answers.single().endsWith(":true"))
    }

    @Test fun tocPagesNeverEnterTheHttpPassageAndRetryKeepsExactly316StoryWords() {
        val bridge = androidx.test.platform.app.InstrumentationRegistry.getArguments()
            .getString("quizBridge") == "true"
        assumeTrue("Needs the local HTTP capture server", bridge)
        TestQuizCapture.reset(failFirst = true)

        val book = ReadingBook("TOC test", "Long", chapters = listOf(
            ReadingChapter("TOC page one", listOf(List(49) { "TOC-ONLY" }.joinToString(" ")), quizEligible = false),
            ReadingChapter("TOC page two", listOf(List(76) { "TOC-ONLY" }.joinToString(" ")), quizEligible = false),
            ReadingChapter("TOC page three", listOf(List(18) { "TOC-ONLY" }.joinToString(" ")), quizEligible = false),
            ReadingChapter("Story one", listOf(List(157) { "b" }.joinToString(" "))),
            ReadingChapter("Story two", listOf(List(159) { "b" }.joinToString(" "))),
            ReadingChapter("Story three", listOf("Another page.")),
            ReadingChapter("End", listOf("The end."))))
        val callbacks = CopyOnWriteArrayList<String>()
        ui.setContent {
            val scope = rememberCoroutineScope()
            val session = remember { ReadingQuizSession(scope, QuizApi::generate) }
            BookQuestTheme {
                ReaderContent(book, {}, Modifier, session, onQuizAnswered = { id, correct ->
                    callbacks += "$id:$correct"
                })
            }
        }

        val next = ui.onNodeWithContentDescription("Next page")
        val tocTitles = listOf("TOC page one", "TOC page two", "TOC page three")
        tocTitles.forEachIndexed { index, title ->
            ui.onNodeWithText(title, substring = false).assertExists()
            ui.onNodeWithText("TOC-ONLY", substring = true).assertExists()
            next.performClick()
            val nextTitle = tocTitles.getOrNull(index + 1) ?: "Story one"
            ui.waitUntil(5000) {
                ui.onAllNodesWithText(nextTitle, substring = false).fetchSemanticsNodes().isNotEmpty()
            }
        }
        ui.onNodeWithText("b b", substring = true).assertExists()
        assertTrue("TOC pages must never send a request", TestQuizCapture.requests().isEmpty())

        readCurrentPage(157)
        next.performClick()
        ui.waitUntil(5000) { ui.onAllNodesWithText("b b", substring = true).fetchSemanticsNodes().isNotEmpty() }
        ui.waitUntil(12_000) { TestQuizCapture.requests().size == 1 }
        val firstRequest = TestQuizCapture.requests().single()
        assertEquals(316, firstRequest.getInt("words"))
        assertFalse(firstRequest.getString("passage").contains("TOC-ONLY"))
        assertEquals(List(157) { "b" }.joinToString(" ") + "\n\n" +
            List(159) { "b" }.joinToString(" "), firstRequest.getString("passage"))
        ui.onNodeWithText("Quiz unavailable · Retry").assertExists()
        next.performClick()
        ui.onNodeWithText("Another page.").assertExists()

        ui.onNodeWithText("Quiz unavailable · Retry").performClick()
        ui.waitUntil(5000) { TestQuizCapture.requests().size == 2 }
        val requests = TestQuizCapture.requests()
        assertEquals(firstRequest.getString("passage"), requests[1].getString("passage"))
        ui.waitUntil(12_000) {
            ui.onAllNodesWithText("Preparing question…").fetchSemanticsNodes().isEmpty()
        }
        ui.onNodeWithText("Which letter came second?").assertDoesNotExist()
        next.performClick()
        ui.onNodeWithText("Which letter came second?").assertExists()
        ui.onNodeWithText("Check").assertIsNotEnabled()
        ui.onNodeWithText("A. a").performClick()
        ui.onNodeWithText("Check").performClick()
        ui.onNodeWithText("Incorrect. Correct answer: b").assertExists()
        ui.onNodeWithText("Continue Reading").performClick()
        ui.onNodeWithText("The end.").assertExists()
        assertEquals(1, callbacks.size)
        assertTrue(callbacks.single().endsWith(":false"))
    }

    @Test fun reselectingSameChapterRequiresFreshReadingTime() {
        val calls = CopyOnWriteArrayList<String>()
        val page = List(200) { "a" }.joinToString(" ")
        val book = ReadingBook("Reader", "Long", chapters = listOf(
            ReadingChapter("First", listOf("Start here.")),
            ReadingChapter("Second", listOf(page)),
            ReadingChapter("Third", listOf("Keep reading.")),
            ReadingChapter("End", listOf("The end."))
        ))
        ui.setContent {
            val scope = rememberCoroutineScope()
            val session = remember { ReadingQuizSession(scope) { passage ->
                calls += passage
                error("Unexpected generation")
            } }
            BookQuestTheme { ReaderContent(book, {}, Modifier, session, onQuizAnswered = { _, _ -> }) }
        }
        readCurrentPage(2)
        ui.onNodeWithText("First").performClick()
        ui.onNode(hasText("First") and hasAnyAncestor(isPopup())).performClick()
        val next = ui.onNodeWithContentDescription("Next page")
        next.performClick()
        ui.onNodeWithText("200 words on page").assertExists()
        next.performClick()
        ui.onNodeWithText("Keep reading.").assertExists()
        ui.runOnIdle { assertTrue(calls.isEmpty()) }
    }

    private fun readCurrentPage(words: Int) {
        SystemClock.sleep(ReadingQuizSession.minimumMillis(words) + 250L)
        ui.mainClock.advanceTimeBy(ReadingQuizSession.minimumMillis(words) + 500L)
        ui.waitForIdle()
    }
}

private object TestQuizCapture {
    private const val baseUrl = "http://127.0.0.1:8000"

    fun reset(failFirst: Boolean) {
        request("/test/reset", JSONObject().put("failFirst", failFirst).toString())
    }

    fun requests(): List<JSONObject> =
        JSONObject(request("/test/requests", null)).getJSONArray("requests").let { array ->
            (0 until array.length()).map { array.getJSONObject(it) }
        }

    private fun request(path: String, body: String?): String {
        val connection = URL(baseUrl + path).openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = 3000
            connection.readTimeout = 3000
            if (body != null) {
                val bytes = body.toByteArray(Charsets.UTF_8)
                connection.requestMethod = "POST"
                connection.doOutput = true
                connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
                connection.setFixedLengthStreamingMode(bytes.size)
                connection.outputStream.use { it.write(bytes) }
            }
            check(connection.responseCode == 200)
            return connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }
}
