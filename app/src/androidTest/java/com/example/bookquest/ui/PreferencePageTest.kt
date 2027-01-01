package com.example.bookquest.ui

import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.createComposeRule
import org.junit.Rule
import org.junit.Test

class PreferencePageTest {

    @get:Rule
    val compose = createComposeRule()

    // AC: UC-002/AC-2
    @Test
    fun habitModeIsOnForANewUser() {
        // No user has id -1, so there are no saved preferences, as for a first visit
        compose.setContent { PreferencePage(userId = -1L) }

        compose.onNode(isToggleable()).assertIsOn()
    }
}
