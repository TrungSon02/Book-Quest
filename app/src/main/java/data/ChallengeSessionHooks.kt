package data

import android.util.Log
import data.dao.ChallengeDao
import data.dao.ChallengeReward
import kotlinx.coroutines.CancellationException
import kotlin.random.Random

// Connects the reading sessions to the daily challenges
internal class ChallengeSessionHooks(
    private val challengeDao: ChallengeDao
) {
    private var lastFailureMillis = 0L

    // A reading session started: may complete "Continue Reading"
    suspend fun onSessionStarted(userId: Long, bookId: Long) {
        update(userId) { date ->
            challengeDao.recordContinueReading(userId, date, bookId, Random.Default)
        }
    }

    // A reading session was saved: may complete "Complete a 15-Minute Reading Session"
    suspend fun onSessionSaved(snapshot: ReadingSessionSnapshot) {
        val seconds = ChallengeRules.sessionSeconds(snapshot.startedAt, snapshot.endedAt)
        if (seconds <= 0) return

        update(snapshot.userId) { date ->
            challengeDao.recordProgress(
                userId = snapshot.userId,
                date = date,
                type = ChallengeType.LONG_SESSION,
                amount = seconds,
                keepBest = true,
                random = Random.Default
            )
        }
    }

    private suspend fun update(userId: Long, block: suspend (date: String) -> ChallengeReward?) {
        try {
            val timezone = challengeDao.getTimezone(userId) ?: "UTC"
            val date = StreakRules.today(timezone).toString()

            val reward = block(date)
            if (reward != null) {
                ChallengeEvents.send(ChallengeEvent.Completed(reward.challengeName, reward.coins))
            }
        } catch (error: Exception) {
            if (error is CancellationException) throw error

            // Nothing was saved (one transaction), and the next session save tries again.
            // The error message is shown at most once a minute, so it can't spam the screen.
            Log.e("ChallengeSessionHooks", "Could not update the daily challenge", error)

            val now = System.currentTimeMillis()
            if (now - lastFailureMillis > 60_000L) {
                lastFailureMillis = now
                ChallengeEvents.send(ChallengeEvent.Failed)
            }
        }
    }
}