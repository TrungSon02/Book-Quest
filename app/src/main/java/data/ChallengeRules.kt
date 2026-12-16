package data

import data.entity.DailyChallengeEntity
import java.time.Duration
import java.time.LocalDateTime
import kotlin.random.Random

object ChallengeRules {

    // Picks one challenge at random from the pool, or null if the pool is empty
    fun pick(pool: List<DailyChallengeEntity>, random: Random): DailyChallengeEntity? {
        if (pool.isEmpty()) return null

        return pool[random.nextInt(pool.size)]
    }

    // How far along the challenge is, from 0.0 to 1.0
    fun fraction(progress: Int, requirement: Int): Float {
        if (requirement <= 0) return 0f

        return (progress.toFloat() / requirement).coerceIn(0f, 1f)
    }

    // The text next to the progress bar, like "2 / 3" or "7:30 / 15:00"
    fun progressLabel(type: ChallengeType?, progress: Int, requirement: Int): String {
        val shown = progress.coerceAtLeast(0).coerceAtMost(requirement.coerceAtLeast(0))

        return when (type) {
            ChallengeType.LONG_SESSION -> "${clock(shown)} / ${clock(requirement)}"
            ChallengeType.READ_WORDS -> "$shown / $requirement words"
            else -> "$shown / $requirement"
        }
    }

    // 450 seconds becomes "7:30"
    private fun clock(totalSeconds: Int): String {
        val minutes = totalSeconds / 60
        val seconds = totalSeconds % 60

        return "$minutes:${seconds.toString().padStart(2, '0')}"
    }

    // The new progress after adding some, never above the target
    fun addCapped(progress: Int, amount: Int, requirement: Int): Int {
        return (progress + amount).coerceIn(0, requirement.coerceAtLeast(0))
    }

    // True when the target has been reached
    fun isReached(progress: Int, requirement: Int): Boolean {
        return requirement > 0 && progress >= requirement
    }

    // "Best so far" progress, like the longest session today, never above the target
    fun bestCapped(progress: Int, value: Int, requirement: Int): Int {
        return maxOf(progress, value.coerceIn(0, requirement.coerceAtLeast(0)))
    }

    // Seconds between two saved session times like "2026-12-10 10:15:00" (0 if unreadable)
    fun sessionSeconds(startedAt: String, endedAt: String): Int {
        return try {
            val start = LocalDateTime.parse(startedAt.replace(' ', 'T'))
            val end = LocalDateTime.parse(endedAt.replace(' ', 'T'))

            Duration.between(start, end).seconds
                .coerceIn(0L, Int.MAX_VALUE.toLong())
                .toInt()
        } catch (error: Exception) {
            0
        }
    }
}