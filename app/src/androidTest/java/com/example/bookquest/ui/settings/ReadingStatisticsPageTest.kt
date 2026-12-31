package com.example.bookquest.ui.settings

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertContentDescriptionContains
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.example.bookquest.ui.theme.BookQuestTheme
import data.WeeklyActivityRules
import data.model.ReadingStatistics
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class ReadingStatisticsPageTest {
    @get:Rule val ui = createComposeRule()
    private val today = LocalDate.of(2026, 12, 9)
    private fun week(vararg dates: String) = WeeklyActivityState.Success(WeeklyActivityRules.build(today, dates.toList()))

    // AC: UC-006/AC-1, UC-006/AC-2
    @Test fun allEightMetricsAndSevenDaysRender() {
        val stats = ReadingStatistics(12, 5, 66720, 48, 42850, 7, 12, 4500)
        ui.setContent { BookQuestTheme { ReadingStatisticsContent(
            ReadingStatisticsState.Success(stats), week("2026-12-07"), {}, {}, {}) } }
        for (metric in ReadingStatisticsFormatting.metrics(stats)) {
            ui.onNodeWithTag("metric_${metric.id}").performScrollTo().assertTextContains(metric.value)
        }
        for (offset in 0L..6L) {
            ui.onNodeWithTag("day_${today.minusDays(2).plusDays(offset)}").performScrollTo().assertExists()
        }
        ui.onNodeWithTag("day_2026-12-07").assertContentDescriptionContains("Qualified", substring = true)
        ui.onNodeWithTag("day_2026-12-08").assertContentDescriptionContains("Missed", substring = true)
        ui.onNodeWithTag("day_2026-12-09").assertContentDescriptionContains("Today pending", substring = true)
        ui.onNodeWithTag("day_2026-12-10").assertContentDescriptionContains("Future", substring = true)
    }

    // AC: UC-006/AC-3
    @Test fun emptyAccountShowsZerosAndNoQualifiedDays() {
        val stats = ReadingStatistics()
        ui.setContent { BookQuestTheme { ReadingStatisticsContent(
            ReadingStatisticsState.Success(stats), week(), {}, {}, {}) } }
        for (metric in ReadingStatisticsFormatting.metrics(stats)) {
            ui.onNodeWithTag("metric_${metric.id}").performScrollTo().assertTextContains(metric.value)
        }
        ui.onNodeWithText("0 of 7 days qualified").performScrollTo().assertExists()
    }

    // AC: UC-006/AC-4
    @Test fun errorsAreIndependentAndRetryCallbacksAreSeparate() {
        val stats = mutableStateOf<ReadingStatisticsState>(ReadingStatisticsState.Success(ReadingStatistics()))
        val activity = mutableStateOf<WeeklyActivityState>(WeeklyActivityState.Error)
        var statisticsRetries = 0
        var weeklyRetries = 0
        ui.setContent { BookQuestTheme { ReadingStatisticsContent(stats.value, activity.value, {},
            { statisticsRetries++; stats.value = ReadingStatisticsState.Success(ReadingStatistics()) },
            { weeklyRetries++; activity.value = week() }) } }
        ui.onNodeWithTag("metric_books_started").assertExists()
        ui.onNodeWithText("Retry weekly activity").performScrollTo().performClick()
        ui.runOnIdle {
            assertEquals(1, weeklyRetries)
            assertEquals(0, statisticsRetries)
            stats.value = ReadingStatisticsState.Error
        }
        ui.onNodeWithTag("day_2026-12-07").assertExists()
        ui.onNodeWithText("Retry statistics").performScrollTo().performClick()
        ui.runOnIdle {
            assertEquals(1, statisticsRetries)
            assertEquals(1, weeklyRetries)
        }
        ui.onNodeWithTag("metric_books_started").assertExists()
    }

    @Test fun loadingStatesAndBackCallback() {
        var backCalls = 0
        ui.setContent { BookQuestTheme { ReadingStatisticsContent(
            ReadingStatisticsState.Loading, WeeklyActivityState.Loading, { backCalls++ }, {}, {}) } }
        // A loading spinner may animate continuously; the Compose test clock handles infinite animations.
        ui.onNodeWithTag("statistics_loading").assertExists()
        ui.onNodeWithTag("weekly_loading").assertExists()
        ui.onNodeWithContentDescription("Back").performClick()
        ui.runOnIdle { assertEquals(1, backCalls) }
    }
}
