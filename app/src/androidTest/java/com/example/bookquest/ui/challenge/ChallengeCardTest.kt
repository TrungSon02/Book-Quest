package com.example.bookquest.ui.challenge

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import data.dao.TodayChallenge
import data.entity.DailyChallengeEntity
import data.entity.UserDailyChallengeEntity
import org.junit.Rule
import org.junit.Test

// UC-014 challenge card. Position under the coin balance is not checked here.
class ChallengeCardTest {

    @get:Rule
    val compose = createComposeRule()

    // AC-partial: UC-014/AC-2
    @Test
    fun showsNameProgressTargetAndReward() {
        val today = TodayChallenge(
            assignment = UserDailyChallengeEntity(
                userId = 1, challengeId = 4, assignedDate = "2026-12-10",
                progress = 120, isCompleted = false
            ),
            challenge = DailyChallengeEntity(
                id = 4, name = "Read at Least 500 Words", description = "Read today",
                requirement = 500, rewardCoins = 30
            )
        )
        compose.setContent { ChallengeCardContent(ChallengeUiState.Ready(today), onRetry = {}) }

        compose.onNodeWithText("Read at Least 500 Words").assertIsDisplayed()
        compose.onNodeWithText("120 / 500 words").assertIsDisplayed()
        compose.onNodeWithText("+30 coins").assertIsDisplayed()
    }
}
