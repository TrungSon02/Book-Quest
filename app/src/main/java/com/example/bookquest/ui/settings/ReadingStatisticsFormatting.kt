package com.example.bookquest.ui.settings

import data.model.ReadingStatistics
import java.text.NumberFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Pure presentation values; no Room writes or business-rule changes. */
internal data class StatisticMetric(val id: String, val label: String, val value: String)

internal object ReadingStatisticsFormatting {
    fun duration(seconds: Long): String {
        val safe = seconds.coerceAtLeast(0L)
        val units = listOf(86_400L to "d", 3_600L to "h", 60L to "m", 1L to "s")
        var remaining = safe
        val parts = mutableListOf<String>()
        for ((unit, label) in units) {
            val amount = remaining / unit
            remaining %= unit
            if (amount > 0) parts.add("$amount$label")
        }
        return if (parts.isEmpty()) "0s" else parts.joinToString(" ")
    }

    fun streak(days: Int): String = "$days ${if (days == 1) "day" else "days"}"

    fun weekRange(start: LocalDate, end: LocalDate, locale: Locale = Locale.getDefault()): String {
        val formatter = DateTimeFormatter.ofPattern("d MMM yyyy", locale)
        return "${start.format(formatter)} – ${end.format(formatter)}"
    }

    fun metrics(stats: ReadingStatistics, locale: Locale = Locale.getDefault()): List<StatisticMetric> {
        val number = NumberFormat.getIntegerInstance(locale)
        return listOf(
            StatisticMetric("books_started", "Total books started", number.format(stats.totalBooksStarted)),
            StatisticMetric("books_completed", "Total books completed", number.format(stats.totalBooksCompleted)),
            StatisticMetric("reading_time", "Total reading time", duration(stats.totalReadingSeconds)),
            StatisticMetric("reading_sessions", "Total reading sessions", number.format(stats.totalReadingSessions)),
            StatisticMetric("words_read", "Total words read", number.format(stats.totalWordsRead)),
            StatisticMetric("longest_session", "Longest reading session", duration(stats.longestSessionSeconds)),
            StatisticMetric("current_streak", "Current reading streak", streak(stats.currentStreak)),
            StatisticMetric("longest_streak", "Longest reading streak", streak(stats.longestStreak))
        )
    }
}
