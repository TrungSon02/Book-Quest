package data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import data.BookPurchaseResult
import data.BookPurchaseRules
import data.entity.BookEntity
import data.entity.CoinTransactionEntity
import data.entity.UserBookCrossRef
import kotlinx.coroutines.flow.Flow

@Dao
interface BookPurchaseDao {

    @Query("SELECT book_id FROM user_books WHERE user_id = :userId")
    fun observeUnlockedBookIds(userId: Long): Flow<List<Long>>

    @Query("SELECT EXISTS(SELECT 1 FROM user_books WHERE user_id = :userId AND book_id = :bookId)")
    suspend fun isBookUnlocked(userId: Long, bookId: Long): Boolean

    @Query("SELECT * FROM books WHERE book_id = :bookId LIMIT 1")
    suspend fun getBookById(bookId: Long): BookEntity?

    @Query("SELECT coin_balance FROM users WHERE user_id = :userId LIMIT 1")
    suspend fun getCoinBalance(userId: Long): Int?

    // Atomic balance check + deduction prevents negative coin balances (BR-003).
    @Query(
        """
        UPDATE users
        SET coin_balance = coin_balance - :price
        WHERE user_id = :userId AND coin_balance >= :price
        """
    )
    suspend fun deductCoinsIfSufficient(userId: Long, price: Int): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertUnlockedBook(ref: UserBookCrossRef): Long

    @Insert
    suspend fun insertTransaction(transaction: CoinTransactionEntity): Long

    /**
     * Atomically unlocks a paid book for [userId], deducts coins, and records a negative
     * coin transaction (UC-010 4.1, AC-2, AC-13, AC-14, AC-15; BR-003).
     * If any database step fails, Room rolls back the entire transaction so balance
     * and ownership remain unchanged.
     */
    @Transaction
    suspend fun purchaseBook(userId: Long, bookId: Long): BookPurchaseResult {
        val book = getBookById(bookId) ?: return BookPurchaseResult.BookNotFound

        if (book.price <= 0) {
            return BookPurchaseResult.FreeBook(bookId)
        }

        val currentBalance = getCoinBalance(userId) ?: return BookPurchaseResult.UserNotFound

        if (isBookUnlocked(userId, bookId)) {
            return BookPurchaseResult.AlreadyOwned(bookId)
        }

        if (!BookPurchaseRules.canAfford(currentBalance, book.price)) {
            return BookPurchaseResult.InsufficientCoins(
                required = book.price,
                balance = currentBalance
            )
        }

        val deductedRows = deductCoinsIfSufficient(userId, book.price)
        if (deductedRows != 1) {
            val latestBalance = getCoinBalance(userId) ?: currentBalance
            return BookPurchaseResult.InsufficientCoins(
                required = book.price,
                balance = latestBalance
            )
        }

        val unlockedRowId = insertUnlockedBook(UserBookCrossRef(userId = userId, bookId = bookId))
        if (unlockedRowId == -1L) {
            throw IllegalStateException("Duplicate book unlock detected for user=$userId, book=$bookId")
        }

        insertTransaction(
            CoinTransactionEntity(
                userId = userId,
                amount = -book.price,
                description = BookPurchaseRules.transactionDescription(book.title)
            )
        )

        val newBalance = getCoinBalance(userId) ?: (currentBalance - book.price)
        return BookPurchaseResult.Success(
            bookId = bookId,
            bookTitle = book.title,
            pricePaid = book.price,
            newBalance = newBalance
        )
    }
}
