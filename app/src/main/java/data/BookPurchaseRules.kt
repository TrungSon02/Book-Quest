package data

// Pure domain rules for popular book purchases (UC-010, BR-003).
// No database or Android dependencies so it can be unit tested directly.
object BookPurchaseRules {

    fun isLocked(price: Int, isOwned: Boolean): Boolean = price > 0 && !isOwned

    fun canAfford(coinBalance: Int, price: Int): Boolean = price > 0 && coinBalance >= price

    fun shortfall(coinBalance: Int, price: Int): Int = (price - coinBalance).coerceAtLeast(0)

    fun transactionDescription(bookTitle: String): String = "Purchased book: $bookTitle"
}

sealed interface BookPurchaseResult {
    data class Success(
        val bookId: Long,
        val bookTitle: String,
        val pricePaid: Int,
        val newBalance: Int
    ) : BookPurchaseResult

    data class AlreadyOwned(val bookId: Long) : BookPurchaseResult
    data class FreeBook(val bookId: Long) : BookPurchaseResult
    data class InsufficientCoins(val required: Int, val balance: Int) : BookPurchaseResult
    data object BookNotFound : BookPurchaseResult
    data object UserNotFound : BookPurchaseResult
    data class Failed(val message: String) : BookPurchaseResult
}
