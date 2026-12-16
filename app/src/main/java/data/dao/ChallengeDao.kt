package data.dao

import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Relation
import androidx.room.Transaction
import data.ChallengeRules
import data.entity.DailyChallengeEntity
import data.entity.UserDailyChallengeEntity
import data.ChallengeType
import data.entity.CoinTransactionEntity
import kotlinx.coroutines.flow.Flow
import kotlin.random.Random

// A user's challenge for one day, together with the challenge itself
data class TodayChallenge(
    @Embedded val assignment: UserDailyChallengeEntity,
    @Relation(parentColumn = "challenge_id", entityColumn = "challenge_id")
    val challenge: DailyChallengeEntity
)

// What the user got for completing their challenge (for the notification)
data class ChallengeReward(
    val challengeName: String,
    val coins: Int
)

@Dao
interface ChallengeDao {

    @Query("SELECT timezone FROM users WHERE user_id = :userId")
    suspend fun getTimezone(userId: Long): String?

    @Query("SELECT * FROM daily_challenges ORDER BY challenge_id")
    suspend fun getChallengePool(): List<DailyChallengeEntity>

    @Query(
        """
        SELECT COUNT(*) FROM user_daily_challenges
        WHERE user_id = :userId AND assigned_date = :date
        """
    )
    suspend fun countAssignments(userId: Long, date: String): Int

    // IGNORE: if the unique (user, date) index says "already assigned", nothing is inserted
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAssignment(assignment: UserDailyChallengeEntity): Long

    @Transaction
    @Query(
        """
        SELECT * FROM user_daily_challenges
        WHERE user_id = :userId AND assigned_date = :date
        LIMIT 1
        """
    )
    fun observeToday(userId: Long, date: String): Flow<TodayChallenge?>

    // Gives the user a random challenge for this date, unless they already have one.
    // Returns the challenge that was just assigned, or null if nothing new was assigned.
    @Transaction
    suspend fun assignIfMissing(userId: Long, date: String, random: Random): DailyChallengeEntity? {
        if (countAssignments(userId, date) > 0) return null

        val chosen = ChallengeRules.pick(getChallengePool(), random) ?: return null
        val challengeId = chosen.id ?: return null

        val inserted = insertAssignment(
            UserDailyChallengeEntity(
                userId = userId,
                challengeId = challengeId,
                assignedDate = date
            )
        )

        return if (inserted == -1L) null else chosen
    }

    @Transaction
    @Query(
        """
    SELECT * FROM user_daily_challenges
    WHERE user_id = :userId AND assigned_date = :date
    LIMIT 1
    """
    )
    suspend fun getToday(userId: Long, date: String): TodayChallenge?

    @Query(
        """
    UPDATE user_daily_challenges SET progress = :progress
    WHERE user_id = :userId AND challenge_id = :challengeId AND assigned_date = :date
    """
    )
    suspend fun saveProgress(userId: Long, challengeId: Long, date: String, progress: Int)

    // Returns 1 only the first time. The "is_completed = 0" part means
// a challenge can never be completed (and paid) twice.
    @Query(
        """
    UPDATE user_daily_challenges SET is_completed = 1, progress = :progress
    WHERE user_id = :userId AND challenge_id = :challengeId
      AND assigned_date = :date AND is_completed = 0
    """
    )
    suspend fun markCompleted(userId: Long, challengeId: Long, date: String, progress: Int): Int

    @Insert
    suspend fun insertCoinTransaction(transaction: CoinTransactionEntity): Long

    @Query("UPDATE users SET coin_balance = coin_balance + :amount WHERE user_id = :userId")
    suspend fun addCoins(userId: Long, amount: Int)

    // Adds progress to today's challenge, if it is of this type.
// Returns the reward only when this event completed the challenge.
    @Transaction
    suspend fun recordProgress(
        userId: Long,
        date: String,
        type: ChallengeType,
        amount: Int,
        keepBest: Boolean,
        random: Random
    ): ChallengeReward? {
        if (amount <= 0) return null

        // A new day may have started while the app was open
        assignIfMissing(userId, date, random)

        val today = getToday(userId, date) ?: return null
        val challenge = today.challenge
        val challengeId = challenge.id ?: return null

        // Today's challenge is a different one, or it is already done
        if (ChallengeType.fromId(challengeId) != type) return null
        if (today.assignment.isCompleted) return null

        val currentProgress = today.assignment.progress

        // Counting challenges add up. The session challenge keeps the longest session.
        val newProgress = if (keepBest) {
            ChallengeRules.bestCapped(currentProgress, amount, challenge.requirement)
        } else {
            ChallengeRules.addCapped(currentProgress, amount, challenge.requirement)
        }

        if (!ChallengeRules.isReached(newProgress, challenge.requirement)) {
            if (newProgress != currentProgress) {
                saveProgress(userId, challengeId, date, newProgress)
            }
            return null
        }

        // Target reached: complete it and pay, all in this one transaction
        val changedRows = markCompleted(userId, challengeId, date, newProgress)
        if (changedRows == 0) return null

        insertCoinTransaction(
            CoinTransactionEntity(
                userId = userId,
                amount = challenge.rewardCoins,
                description = "Daily challenge: ${challenge.name}"
            )
        )
        addCoins(userId, challenge.rewardCoins)

        return ChallengeReward(challenge.name, challenge.rewardCoins)
    }

    // How many saved progress rows say this book was started (progress is not 0)
    @Query(
        """
    SELECT COUNT(*) FROM reading_progress
    WHERE user_id = :userId AND book_id = :bookId AND progress_percent > 0
    """
    )
    suspend fun countStartedBook(userId: Long, bookId: Long): Int

    // A reading session started: completes "Continue Reading" if the book was started before
    @Transaction
    suspend fun recordContinueReading(
        userId: Long,
        date: String,
        bookId: Long,
        random: Random
    ): ChallengeReward? {
        if (countStartedBook(userId, bookId) == 0) return null

        return recordProgress(
            userId = userId,
            date = date,
            type = ChallengeType.CONTINUE_READING,
            amount = 1,
            keepBest = false,
            random = random
        )
    }


}