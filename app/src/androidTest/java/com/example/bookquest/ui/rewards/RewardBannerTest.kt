package com.example.bookquest.ui.rewards

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.lifecycle.viewmodel.compose.viewModel
import org.junit.Rule
import org.junit.Test

class RewardBannerTest {
    @get:Rule val compose = createComposeRule()

    // The banner is checked, not the messages the app builds for each reward
    // AC: UC-009/AC-5
    // AC-partial: UC-009/AC-4
    @Test fun aNoticeAppearsAndGoesAwayByItself() {
        lateinit var rewards: RewardViewModel
        compose.setContent {
            rewards = viewModel()
            RewardBannerHost()
        }
        compose.runOnIdle { rewards.addNotice("+15 coins") }
        compose.onNodeWithText("+15 coins").assertIsDisplayed()
        compose.mainClock.advanceTimeBy(6_000)
        compose.onNodeWithText("+15 coins").assertDoesNotExist()
    }
}
