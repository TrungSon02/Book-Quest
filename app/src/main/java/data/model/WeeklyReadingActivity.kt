package data.model

import java.time.LocalDate

/** Calendar state describes actual qualification, not whether a streak was protected. */
enum class ReadingDayStatus { QUALIFIED, MISSED, TODAY_PENDING, FUTURE }

data class ReadingActivityDay(val date: LocalDate, val status: ReadingDayStatus)

data class WeeklyReadingActivity(
    val weekStart: LocalDate,
    val today: LocalDate,
    val days: List<ReadingActivityDay>
) {
    val weekEnd: LocalDate get() = weekStart.plusDays(6)
}
