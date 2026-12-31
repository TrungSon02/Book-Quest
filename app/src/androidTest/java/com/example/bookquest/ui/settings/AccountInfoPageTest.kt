package com.example.bookquest.ui.settings

import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class AccountInfoPageTest {
    @get:Rule val compose = createComposeRule()

    private fun show(onSave: suspend (AccountUpdate) -> SaveResult) = compose.setContent {
        AccountInfoPage(AccountState(0, "reader", "r@test.com"), onSave, onSaved = {}, onBack = {})
    }

    // AC: UC-012/AC-6
    @Test fun unchangedDetailsCannotBeSaved() {
        show { SaveResult.Success }
        compose.onNodeWithText("Save Changes").assertIsNotEnabled()
    }

    // AC-partial: UC-012/AC-5, UC-012/AC-12
    @Test fun aRejectedSaveShowsTheReason() {
        show { SaveResult.Failure("That username is taken") }
        compose.onNodeWithText("Username").performTextReplacement("other")
        compose.onNodeWithText("Save Changes").performScrollTo().performClick()
        compose.onNodeWithText("That username is taken").assertExists()
    }
}
