package com.example.bookquest.reminder

import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Test

class ReminderScheduleTest {
    private val now = ZonedDateTime.parse("2026-12-10T16:00:00Z")

    // AC-partial: UC-011/AC-2, UC-011/AC-4
    @Test fun nextReminderIsTodayOrTomorrow() {
        assertEquals(3_600_000L, ReminderScheduler.delayMillis("17:00", now))
        assertEquals(23 * 3_600_000L, ReminderScheduler.delayMillis("15:00", now))
        assertEquals(24 * 3_600_000L, ReminderScheduler.delayMillis("16:00", now))
    }
}
