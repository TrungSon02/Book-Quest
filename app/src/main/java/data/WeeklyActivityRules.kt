package data

import data.model.ReadingActivityDay
import data.model.ReadingDayStatus
import data.model.WeeklyReadingActivity
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters

/** Pure calendar calculations; deliberately not a second streak qualification system. */
object WeeklyActivityRules {
    fun localDate(now: Instant, timezone: String): LocalDate {
        val zone = try { ZoneId.of(timezone) } catch (_: java.time.DateTimeException) {
            ZoneId.systemDefault() // Same fallback as the existing StreakRules.
        }
        return now.atZone(zone).toLocalDate()
    }

    fun weekStart(today: LocalDate): LocalDate =
        today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

    fun build(today: LocalDate, qualifiedDates: Collection<String>): WeeklyReadingActivity {
        val start = weekStart(today)
        val qualified = qualifiedDates.toSet()
        val days = (0L..6L).map { offset ->
            val date = start.plusDays(offset)
            val status = when {
                date.isAfter(today) -> ReadingDayStatus.FUTURE
                date.toString() in qualified -> ReadingDayStatus.QUALIFIED
                date == today -> ReadingDayStatus.TODAY_PENDING
                else -> ReadingDayStatus.MISSED
            }
            ReadingActivityDay(date, status)
        }
        return WeeklyReadingActivity(start, today, days)
    }
}
