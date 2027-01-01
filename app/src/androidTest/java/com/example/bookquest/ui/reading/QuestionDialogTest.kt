package com.example.bookquest.ui.reading

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class QuestionDialogTest {
    @get:Rule val compose = createComposeRule()

    // AC: UC-007/AC-6, UC-007/AC-7, UC-007/AC-8
    @Test fun showsTheResultThenResumesReading() {
        var answers = 0
        var done = 0
        compose.setContent {
            QuestionDialog(
                questions = listOf(ReadingQuestion("Which one?", listOf("Red", "Blue", "Green", "Pink"), 1, "Why")),
                onDismiss = {},
                showSummary = false,
                onAnswered = { answers++ },
                onDone = { done++ },
                allowDismiss = false
            )
        }
        compose.onNodeWithText("Which one?").assertIsDisplayed()
        compose.onNodeWithText("A. Red").performClick()
        compose.onNodeWithText("Check").performClick()
        compose.onNodeWithText("Incorrect. Correct answer: Blue").assertExists()
        compose.onNodeWithText("Check").assertDoesNotExist()
        compose.onNodeWithText("Continue Reading").performClick()
        compose.runOnIdle {
            assertEquals(1, answers)
            assertEquals(1, done)
        }
    }
}
