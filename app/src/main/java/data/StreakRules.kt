package data

import java.time.LocalDate
import java.time.ZoneId

// What a successful streak claim produces
data class StreakClaim(
    val newStreak: Int,
    val longestStreak: Int
)

// Streak rules for Normal Mode (BR-002).
// No database or Android code in here, so every rule can be tested with plain dates.
object StreakRules {

    // Today's calendar date in the user's own timezone
    fun today(timezoneId: String): LocalDate {
        val zone = try {
            ZoneId.of(timezoneId)
        } catch (error: Exception) {
            ZoneId.systemDefault()
        }
        return LocalDate.now(zone)
    }

    // Reads a saved day like "2026-12-06", or null if there is none
    fun parseDay(text: String?): LocalDate? {
        if (text == null) return null

        return try {
            LocalDate.parse(text)
        } catch (error: Exception) {
            null
        }
    }

    // Called when the user answers a question correctly.
    // Returns null if today's streak was already claimed.
    fun claim(
        currentStreak: Int,
        longestStreak: Int,
        lastClaimedDay: LocalDate?,
        today: LocalDate
    ): StreakClaim? {

        // Already claimed today. A saved day in the future (the phone clock
        // was set back) also counts as claimed, so it can't be abused.
        if (lastClaimedDay != null && !lastClaimedDay.isBefore(today)) {
            return null
        }

        val claimedYesterday = lastClaimedDay == today.minusDays(1)
        val newStreak = if (claimedYesterday) currentStreak + 1 else 1
        val newLongest = maxOf(longestStreak, newStreak)

        return StreakClaim(newStreak, newLongest)
    }

    // True when at least one whole day was missed, so the streak is over
    fun isBroken(lastClaimedDay: LocalDate?, today: LocalDate): Boolean {
        if (lastClaimedDay == null) return true

        return lastClaimedDay.isBefore(today.minusDays(1))
    }
}