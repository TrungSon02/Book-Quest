package com.example.bookquest.ui.settings

import data.model.ReadingStatistics
import java.time.LocalDate
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test

class ReadingStatisticsFormattingTest {
    @Test fun durationPreservesSecondsAndDays() {
        assertEquals("0s", ReadingStatisticsFormatting.duration(0))
        assertEquals("59s", ReadingStatisticsFormatting.duration(59))
        assertEquals("1m 1s", ReadingStatisticsFormatting.duration(61))
        assertEquals("1h 1m 1s", ReadingStatisticsFormatting.duration(3661))
        assertEquals("1d 1h 1m 1s", ReadingStatisticsFormatting.duration(90061))
        assertEquals("0s", ReadingStatisticsFormatting.duration(-1))
    }

    @Test fun durationDoesNotOverflowAtLargeTotals() {
        assertEquals("24855d 3h 14m 8s", ReadingStatisticsFormatting.duration(2_147_483_648L))
        assertEquals("106751991167300d 15h 30m 7s", ReadingStatisticsFormatting.duration(Long.MAX_VALUE))
    }

    @Test fun singularAndPluralStreak() {
        assertEquals("0 days", ReadingStatisticsFormatting.streak(0))
        assertEquals("1 day", ReadingStatisticsFormatting.streak(1))
        assertEquals("12 days", ReadingStatisticsFormatting.streak(12))
    }

    @Test fun allEightMetricsHaveDistinctIdsAndCorrectValues() {
        val metrics = ReadingStatisticsFormatting.metrics(
            ReadingStatistics(12, 5, 66720, 48, 42850, 7, 12, 4500), Locale.US)
        assertEquals(8, metrics.size)
        assertEquals(8, metrics.map { it.id }.toSet().size)
        assertEquals(mapOf("books_started" to "12", "books_completed" to "5",
            "reading_time" to "18h 32m", "reading_sessions" to "48", "words_read" to "42,850",
            "longest_session" to "1h 15m", "current_streak" to "7 days", "longest_streak" to "12 days"),
            metrics.associate { it.id to it.value })
    }

    @Test fun emptyAccountFormatsAllZeroValues() {
        assertEquals(listOf("0", "0", "0s", "0", "0", "0s", "0 days", "0 days"),
            ReadingStatisticsFormatting.metrics(ReadingStatistics(), Locale.US).map { it.value })
    }

    @Test fun localeAndLargeWordCounts() {
        val stats = ReadingStatistics(totalWordsRead = 3_000_000_000L)
        assertEquals("3,000,000,000", ReadingStatisticsFormatting.metrics(stats, Locale.US)[4].value)
        assertEquals("3.000.000.000", ReadingStatisticsFormatting.metrics(stats, Locale.GERMANY)[4].value)
    }

    @Test fun weekRangeIncludesBothYears() {
        assertEquals("28 Dec 2026 – 3 Jan 2027", ReadingStatisticsFormatting.weekRange(
            LocalDate.of(2026, 12, 28), LocalDate.of(2027, 1, 3), Locale.US))
    }
}
