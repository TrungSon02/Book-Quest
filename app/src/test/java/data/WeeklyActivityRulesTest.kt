package data

import data.model.ReadingDayStatus.*
import java.time.Instant
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class WeeklyActivityRulesTest {
    // AC-partial: UC-006/AC-2, UC-006/AC-3
    @Test fun emptyWeekHasSevenDaysAndTodayIsPending() {
        val week = WeeklyActivityRules.build(LocalDate.parse("2026-12-09"), emptyList())
        assertEquals(LocalDate.parse("2026-12-07"), week.weekStart)
        assertEquals(LocalDate.parse("2026-12-13"), week.weekEnd)
        assertEquals(listOf(MISSED, MISSED, TODAY_PENDING, FUTURE, FUTURE, FUTURE, FUTURE),
            week.days.map { it.status })
    }
    // AC-partial: UC-006/AC-2
    @Test fun qualifiedDaysAreUniqueAndFutureRowsDoNotCount() {
        val week = WeeklyActivityRules.build(LocalDate.parse("2026-12-09"),
            listOf("2026-12-06", "2026-12-07", "2026-12-07", "2026-12-09", "2026-12-10", "bad"))
        assertEquals(listOf(QUALIFIED, MISSED, QUALIFIED, FUTURE, FUTURE, FUTURE, FUTURE),
            week.days.map { it.status })
    }
    @Test fun sundayAndMondayUseDifferentWeeks() {
        assertEquals(LocalDate.parse("2026-12-07"), WeeklyActivityRules.weekStart(LocalDate.parse("2026-12-13")))
        assertEquals(LocalDate.parse("2026-12-14"), WeeklyActivityRules.weekStart(LocalDate.parse("2026-12-14")))
    }
    @Test fun weekCanCrossYearBoundary() {
        val week = WeeklyActivityRules.build(LocalDate.parse("2027-01-01"), listOf("2026-12-31"))
        assertEquals(LocalDate.parse("2026-12-28"), week.weekStart)
        assertEquals(LocalDate.parse("2027-01-03"), week.weekEnd)
        assertEquals(QUALIFIED, week.days[3].status)
    }
    @Test fun timezoneDeterminesLocalDate() {
        val instant = Instant.parse("2026-12-13T18:00:00Z")
        assertEquals(LocalDate.parse("2026-12-14"), WeeklyActivityRules.localDate(instant, "Asia/Ho_Chi_Minh"))
        assertEquals(LocalDate.parse("2026-12-13"), WeeklyActivityRules.localDate(instant, "UTC"))
    }
    @Test fun invalidTimezoneMatchesDeviceFallback() {
        val instant = Instant.parse("2026-12-13T18:00:00Z")
        assertEquals(instant.atZone(java.time.ZoneId.systemDefault()).toLocalDate(),
            WeeklyActivityRules.localDate(instant, "Invalid/Zone"))
    }
}
