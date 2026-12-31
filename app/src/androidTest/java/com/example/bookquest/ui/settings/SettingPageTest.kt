package com.example.bookquest.ui.settings

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class SettingPageTest {
    @get:Rule val compose = createComposeRule()

    // AC: UC-012/AC-13, UC-012/AC-14, UC-012/AC-15, UC-012/AC-16
    // AC-partial: UC-012/AC-1, UC-012/AC-17
    @Test fun everyEntryIsShownAndOpensItsPage() {
        val opened = mutableListOf<String>()
        compose.setContent {
            SettingPage(
                coinBalance = 10,
                onAccountInfoClick = { opened += "Account information" },
                onPreferencesClick = { opened += "Reading preferences" },
                onStatisticsClick = { opened += "Reading statistics" },
                onShopClick = { opened += "Shop" },
                onCoinHistoryClick = { opened += "Coin transaction history" },
                onRemindersClick = { opened += "Reading reminder settings" },
                onSignOutClick = { opened += "Sign out" }
            )
        }
        val entries = listOf("Account information", "Reading preferences", "Reading statistics",
            "Shop", "Coin transaction history", "Reading reminder settings", "Sign out")
        entries.forEach { compose.onNodeWithText(it).performScrollTo().performClick() }
        compose.runOnIdle { assertEquals(entries, opened) }
    }
}
