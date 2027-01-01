package com.example.bookquest.ui.reading

import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.example.bookquest.ui.theme.BookQuestTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class ReaderNavigationTest {
    @get:Rule val compose = createComposeRule()

    private var backs = 0

    private fun show() = compose.setContent {
        val scope = rememberCoroutineScope()
        val session = remember { ReadingQuizSession(scope) { error("No quiz expected") } }
        BookQuestTheme {
            ReaderContent(
                ReadingBook("Title", "Author", chapters = listOf(
                    ReadingChapter("One", listOf("First chapter text.")),
                    ReadingChapter("Two", listOf("Second chapter text."))
                )),
                { backs++ }, Modifier, session, { _, _ -> }
            )
        }
    }

    private fun see(text: String) {
        compose.waitUntil(5_000) {
            compose.onAllNodes(androidx.compose.ui.test.hasText(text, substring = true))
                .fetchSemanticsNodes().isNotEmpty()
        }
    }

    // AC: UC-004/AC-3, UC-004/AC-4, UC-004/AC-5
    @Test fun pagesCrossChaptersAndStopAtTheEnds() {
        show()
        see("First chapter text.")
        compose.onNodeWithContentDescription("Previous page").assertIsNotEnabled()
        compose.onNodeWithContentDescription("Next page").performClick()
        see("Second chapter text.")
        compose.onNodeWithContentDescription("Next page").assertIsNotEnabled()
        compose.onNodeWithContentDescription("Previous page").performClick()
        see("First chapter text.")
    }

    private fun size(): Int {
        see("%")
        return compose.onNode(androidx.compose.ui.test.hasText("%", substring = true)).fetchSemanticsNode()
            .config[androidx.compose.ui.semantics.SemanticsProperties.Text].first().text
            .filter { it.isDigit() }.toInt()
    }

    // AC: UC-004/AC-6, UC-004/AC-7
    @Test fun textSizeButtonsMakeTextLargerAndSmaller() {
        show()
        val start = size()
        compose.onNodeWithText("A+").performClick()
        val larger = size()
        org.junit.Assert.assertTrue(larger > start)
        compose.onNodeWithText("A-").performClick()
        org.junit.Assert.assertTrue(size() < larger)
    }

    // AC: UC-004/AC-8
    @Test fun backLeavesTheReader() {
        show()
        compose.onNodeWithContentDescription("Back to home").performClick()
        compose.runOnIdle { assertEquals(1, backs) }
    }
}
