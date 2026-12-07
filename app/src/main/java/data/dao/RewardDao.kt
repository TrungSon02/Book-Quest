package data.dao

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import data.CoinRules
import data.StreakRules
import data.entity.CoinTransactionEntity
import data.entity.DailyActivityEntity
import kotlinx.coroutines.flow.Flow

// The streak columns of one user (not a table, just a query result)
data class StreakState(
    @ColumnInfo(name = "current_reading_streak") val currentStreak: Int,
    @ColumnInfo(name = "longest_streak") val longestStreak: Int,
    @ColumnInfo(name = "last_day_streak_claimed") val lastClaimedDay: String?,
    @ColumnInfo(name = "timezone") val timezone: String
)

// What a streak claim gave the user (the reward notification will use this)
data class StreakReward(
    val streak: Int,
    val coinsEarned: Int
)

// Everything one correct answer gave the user
data class AnswerReward(
    val questionCoins: Int,
    val streak: StreakReward?
)

@Dao
interface RewardDao {

    @Query(
        """
        SELECT current_reading_streak, longest_streak, last_day_streak_claimed, timezone
        FROM users
        WHERE user_id = :userId
        """
    )
    suspend fun getStreakState(userId: Long): StreakState?

    @Query(
        """
        UPDATE users
        SET current_reading_streak = :streak,
            longest_streak = :longest,
            last_day_streak_claimed = :day
        WHERE user_id = :userId
        """
    )
    suspend fun saveStreak(userId: Long, streak: Int, longest: Int, day: String)

    @Query("UPDATE users SET current_reading_streak = 0 WHERE user_id = :userId")
    suspend fun resetStreak(userId: Long)

    // Called when the user answers a question correctly.
    // Returns null if today's streak was already claimed.
    @Transaction
    suspend fun claimTodayStreak(userId: Long): StreakReward? {
        val state = getStreakState(userId) ?: return null
        val today = StreakRules.today(state.timezone)

        val claim = StreakRules.claim(
            currentStreak = state.currentStreak,
            longestStreak = state.longestStreak,
            lastClaimedDay = StreakRules.parseDay(state.lastClaimedDay),
            today = today
        ) ?: return null

        saveStreak(userId, claim.newStreak, claim.longestStreak, today.toString())
        // Remember this day for the weekly activity calendar (UC-006)
        insertDailyActivity(DailyActivityEntity(userId = userId, date = today.toString()))

        // The streak and its coins are saved together
        val coins = CoinRules.streakReward(claim.newStreak)
        if (coins > 0) {
            earnCoins(userId, coins, "Reading streak: ${claim.newStreak} days")
        }

        return StreakReward(streak = claim.newStreak, coinsEarned = coins)
    }

    // Called when the user logs in: a missed day ends the streak
    @Transaction
    suspend fun refreshStreak(userId: Long) {
        val state = getStreakState(userId) ?: return
        val today = StreakRules.today(state.timezone)
        val lastClaimedDay = StreakRules.parseDay(state.lastClaimedDay)

        if (state.currentStreak > 0 && StreakRules.isBroken(lastClaimedDay, today)) {
            resetStreak(userId)
        }
    }

    @Insert
    suspend fun insertTransaction(transaction: CoinTransactionEntity): Long

    @Query("UPDATE users SET coin_balance = coin_balance + :amount WHERE user_id = :userId")
    suspend fun addToBalance(userId: Long, amount: Int)

    // Records the transaction and adds the coins in ONE database transaction:
// either both happen or neither does (UC-009, coin balance update failure)
    @Transaction
    suspend fun earnCoins(userId: Long, amount: Int, description: String) {
        require(amount > 0) { "Earned coins must be positive" }

        insertTransaction(
            CoinTransactionEntity(
                userId = userId,
                amount = amount,
                description = description
            )
        )
        addToBalance(userId, amount)
    }

    // A correct answer earns the question coins, and may also claim the day's streak.
    // All of it is one transaction: if anything fails, nothing is saved.
    @Transaction
    suspend fun rewardCorrectAnswer(userId: Long): AnswerReward {
        earnCoins(userId, CoinRules.QUESTION_REWARD, "Correct answer")
        val streakReward = claimTodayStreak(userId)

        return AnswerReward(
            questionCoins = CoinRules.QUESTION_REWARD,
            streak = streakReward
        )
    }

    // One row per claimed day. IGNORE means saving the same day twice is simply skipped.
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertDailyActivity(activity: DailyActivityEntity): Long

    // Newest first. Two rewards saved in the same second are ordered by their id.
    @Query(
        """
    SELECT * FROM coin_transactions
    WHERE user_id = :userId
    ORDER BY transaction_at DESC, transaction_id DESC
    """
    )
    fun observeTransactions(userId: Long): Flow<List<CoinTransactionEntity>>
}