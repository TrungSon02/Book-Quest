package com.example.bookquest.ui.reading

import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import com.example.bookquest.ui.theme.BookQuestTheme
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class PassageContentTest {
    @get:Rule val compose = createComposeRule()

    // AC: UC-007/AC-13
    @Test fun nonReadingPagesAreLeftOutOfThePassage() {
        val sent = mutableListOf<String>()
        compose.setContent {
            val scope = rememberCoroutineScope()
            val session = remember {
                ReadingQuizSession(scope) {
                    sent += it
                    GeneratedQuiz("q", ReadingQuestion("?", listOf("a", "b", "c", "d"), 0, "a"))
                }
            }
            BookQuestTheme {
                ReaderContent(
                    ReadingBook("Title", "Author", chapters = listOf(
                        ReadingChapter("One", listOf("alpha ".repeat(20))),
                        ReadingChapter("Preface", listOf("secret ".repeat(20)), quizEligible = false),
                        ReadingChapter("Two", listOf("omega ".repeat(250)))
                    )),
                    {}, Modifier, session, { _, _ -> }
                )
            }
        }
        compose.waitUntil(10_000) { sent.isNotEmpty() }
        assertTrue(sent.first().contains("omega"))
        assertFalse(sent.first().contains("secret"))
    }
}
