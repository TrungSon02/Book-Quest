package data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import data.HabitRules
import data.HabitStatus
import data.entity.CoinTransactionEntity
import data.entity.HabitProgressEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface HabitDao {

    @Query("SELECT * FROM habit_program_progress WHERE user_id = :userId LIMIT 1")
    suspend fun getProgress(userId: Long): HabitProgressEntity?

    @Query("SELECT * FROM habit_program_progress WHERE user_id = :userId LIMIT 1")
    fun observeProgress(userId: Long): Flow<HabitProgressEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveProgress(progress: HabitProgressEntity): Long

    @Query("DELETE FROM habit_program_progress WHERE user_id = :userId")
    suspend fun deleteProgress(userId: Long)

    @Query("UPDATE users SET habit_21d_enabled = 0 WHERE user_id = :userId")
    suspend fun disableHabitMode(userId: Long)

    @Query("SELECT COUNT(*) FROM coin_transactions WHERE user_id = :userId AND description = :description")
    suspend fun countTransactions(userId: Long, description: String): Int

    @Insert
    suspend fun insertCoinTransaction(transaction: CoinTransactionEntity): Long

    @Query("UPDATE users SET coin_balance = coin_balance + :amount WHERE user_id = :userId")
    suspend fun addCoins(userId: Long, amount: Int)

    @Transaction
    suspend fun saveAdvance(progress: HabitProgressEntity): Boolean {
        saveProgress(progress)

        if (progress.status != HabitStatus.COMPLETED.name) return false

        disableHabitMode(progress.userId)

        if (countTransactions(progress.userId, HabitRules.COMPLETION_DESCRIPTION) > 0) return false

        insertCoinTransaction(
            CoinTransactionEntity(
                userId = progress.userId,
                amount = HabitRules.COMPLETION_COINS,
                description = HabitRules.COMPLETION_DESCRIPTION
            )
        )
        addCoins(progress.userId, HabitRules.COMPLETION_COINS)
        return true
    }
}