package com.example.bookquest.ui.reading

import androidx.activity.ComponentActivity
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.Lifecycle
import com.example.bookquest.ui.theme.BookQuestTheme
import java.util.concurrent.CopyOnWriteArrayList
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.Assume.assumeTrue
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

class QuizReaderTest {
    @get:Rule val ui = createAndroidComposeRule<ComponentActivity>()

    @org.junit.Ignore("Out of date: pages under 200 words no longer create a question. Needs rewriting.") 
    @Test fun backgroundTimeDoesNotQualifyAndFinalPageCanShowQuestion() {
        val calls = CopyOnWriteArrayList<String>()
        val credited = CopyOnWriteArrayList<Int>()
        val progress = CopyOnWriteArrayList<Double>()
        val question = ReadingQuestion("What happened?", listOf("a", "b", "c", "d"), 0, "a")
        ui.setContent {
            val scope = rememberCoroutineScope()
            val tracker = remember { data.PageReadingTracker { credited += it } }
            val session = remember { ReadingQuizSession(scope) { calls += it; GeneratedQuiz("one", question) } }
            BookQuestTheme {
                ReaderContent(ReadingBook("Title", "Author", chapters = listOf(
                    ReadingChapter("Chapter", listOf("A short final page.")))
                ), {}, Modifier, session, { _, _ -> }, wordTracker = tracker,
                    onProgressChanged = { _, percent -> progress += percent })
            }
        }
        ui.waitForIdle()
        ui.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
        Thread.sleep(10_300)
        assertTrue(calls.isEmpty())
        ui.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        ui.waitUntil(14_000) { calls.size == 1 }
        assertEquals(listOf(4), credited.toList())
        assertTrue(progress.isEmpty())
        ui.onNodeWithText("Preparing question…").assertDoesNotExist()
        ui.onNodeWithText("Quiz unavailable · Retry").assertDoesNotExist()
        ui.onNodeWithContentDescription("Next page").performClick()
        ui.onNodeWithText(question.question).assertExists()
        ui.onNodeWithText("Check").assertIsNotEnabled()
        ui.onNodeWithText("A. a").performClick()
        ui.onNodeWithText("Check").performClick()
        ui.onNodeWithText("Continue Reading").performClick()
        ui.onNodeWithContentDescription("Next page").assertIsNotEnabled()
        ui.onNodeWithContentDescription("Back to home").performClick()
        assertEquals(100.0, progress.single(), 0.001)
        assertEquals(1, calls.size)
        assertEquals(listOf(4), credited.toList())
    }

    @org.junit.Ignore("Out of date: pages under 200 words no longer create a question. Needs rewriting.") 
    @Test fun automaticRetryPreservesPassageAndNavigationContinues() {
        val calls = CopyOnWriteArrayList<String>()
        val hold = CompletableDeferred<GeneratedQuiz>()
        ui.setContent {
            val scope = rememberCoroutineScope()
            val session = remember { ReadingQuizSession(scope) {
                calls += it
                if (calls.size == 1) error("offline")
                hold.await()
            } }
            BookQuestTheme {
                ReaderContent(ReadingBook("Title", "Author", chapters = listOf(
                    ReadingChapter("First", listOf("Read this page.")),
                    ReadingChapter("Second", listOf("Keep reading.")))
                ), {}, Modifier, session, { _, _ -> })
            }
        }
        ui.waitUntil(14_000) { calls.size == 1 }
        ui.onNodeWithContentDescription("Next page").performClick()
        ui.onNodeWithText("Keep reading.").assertExists()
        ui.onNodeWithText("Quiz unavailable · Retry").assertDoesNotExist()
        ui.waitUntil(9_000) { calls.size == 2 }
        assertEquals(calls.first(), calls.last())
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
            ReadingChapter("Story one", listOf(List(116) { "b" }.joinToString(" "))),
            ReadingChapter("Story two", listOf(List(200) { "b" }.joinToString(" "))),
            ReadingChapter("End", listOf("The end."))))
        val callbacks = CopyOnWriteArrayList<String>()
        val retries = CopyOnWriteArrayList<Long>()
        ui.setContent {
            val scope = rememberCoroutineScope()
            val session = remember {
                ReadingQuizSession(scope, { millis ->
                    retries += millis
                    kotlinx.coroutines.delay(millis)
                }, QuizApi::generate)
            }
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

        // Network I/O runs in real time. The reading and retry timers use Compose's clock.
        ui.mainClock.advanceTimeBy(data.ReadingTimeRules.minimumMillis(200) + 100)
        ui.waitUntil(12_000) { retries.isNotEmpty() }
        assertEquals(listOf(5_000L), retries.toList())
        val firstRequest = TestQuizCapture.requests().single()
        assertEquals(316, firstRequest.getInt("words"))
        assertFalse(firstRequest.getString("passage").contains("TOC-ONLY"))
        assertEquals(List(116) { "b" }.joinToString(" ") + "\n\n" +
            List(200) { "b" }.joinToString(" "), firstRequest.getString("passage"))
        next.performClick()
        ui.onNodeWithText("Story two").assertExists()
        ui.mainClock.advanceTimeBy(5_100)
        ui.waitUntil(12_000) {
            ui.onAllNodesWithText("Question ready · Next").fetchSemanticsNodes().isNotEmpty()
        }
        val requests = TestQuizCapture.requests()
        assertEquals(2, requests.size)
        assertEquals(firstRequest.getString("passage"), requests[1].getString("passage"))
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
