package data

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StreakRulesTest {

    private val today = LocalDate.of(2026, 12, 6)

    @Test
    fun firstEverClaimStartsAtOne() {
        val claim = StreakRules.claim(0, 0, null, today)

        assertEquals(StreakClaim(newStreak = 1, longestStreak = 1), claim)
    }

    @Test
    fun claimedYesterdayExtendsTheStreak() {
        val claim = StreakRules.claim(4, 4, today.minusDays(1), today)

        assertEquals(StreakClaim(newStreak = 5, longestStreak = 5), claim)
    }

    @Test
    fun longestStreakIsKeptWhenItIsHigher() {
        val claim = StreakRules.claim(2, 9, today.minusDays(1), today)

        assertEquals(StreakClaim(newStreak = 3, longestStreak = 9), claim)
    }

    // AC-partial: UC-009/AC-6
    @Test
    fun claimedTodayCannotBeClaimedAgain() {
        assertNull(StreakRules.claim(4, 4, today, today))
    }

    @Test
    fun missedADayRestartsAtOne() {
        val claim = StreakRules.claim(6, 6, today.minusDays(2), today)

        assertEquals(StreakClaim(newStreak = 1, longestStreak = 6), claim)
    }

    @Test
    fun aClaimedDayInTheFutureCountsAsClaimed() {
        assertNull(StreakRules.claim(3, 3, today.plusDays(2), today))
    }

    @Test
    fun streakIsAliveWhenClaimedYesterdayOrToday() {
        assertFalse(StreakRules.isBroken(today.minusDays(1), today))
        assertFalse(StreakRules.isBroken(today, today))
    }

    @Test
    fun streakIsBrokenAfterAMissedDay() {
        assertTrue(StreakRules.isBroken(today.minusDays(2), today))
        assertTrue(StreakRules.isBroken(null, today))
    }
}