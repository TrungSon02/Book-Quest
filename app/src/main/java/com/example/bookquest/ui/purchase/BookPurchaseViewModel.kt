package com.example.bookquest.ui.purchase

import android.app.Application
import android.content.Context
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import data.AppDatabase
import data.BookPurchaseResult
import data.BookPurchaseRules
import data.entity.BookEntity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

interface BookPurchaseGateway {
    fun observeUnlockedBookIds(userId: Long): Flow<List<Long>>
    fun observeCoinBalance(userId: Long): Flow<Int>
    suspend fun purchaseBook(userId: Long, bookId: Long): BookPurchaseResult
}

class RoomBookPurchaseGateway(
    private val db: AppDatabase
) : BookPurchaseGateway {
    override fun observeUnlockedBookIds(userId: Long): Flow<List<Long>> =
        db.bookPurchaseDao().observeUnlockedBookIds(userId)

    override fun observeCoinBalance(userId: Long): Flow<Int> =
        db.userDao().observeUserById(userId).map { it?.coinBalance ?: 0 }

    override suspend fun purchaseBook(userId: Long, bookId: Long): BookPurchaseResult =
        db.bookPurchaseDao().purchaseBook(userId, bookId)
}

/**
 * Pure state/business coordinator for UC-010 (Purchase a Popular Book),
 * separated from Android Application context so every acceptance criterion
 * can be verified with fast JVM unit tests as well as Room DAO tests.
 */
class BookPurchaseCoordinator(
    private val userId: Long?,
    private val gateway: BookPurchaseGateway
) {
    private val _pendingBook = MutableStateFlow<BookEntity?>(null)
    val pendingBook: StateFlow<BookEntity?> = _pendingBook.asStateFlow()

    private val _isPurchasing = MutableStateFlow(false)
    val isPurchasing: StateFlow<Boolean> = _isPurchasing.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    fun observeUnlockedBookIds(): Flow<Set<Long>> =
        if (userId == null) {
            flowOf(emptySet())
        } else {
            gateway.observeUnlockedBookIds(userId)
                .map { it.toSet() }
                .catch { error ->
                    if (error is CancellationException) throw error
                    emit(emptySet())
                }
        }

    fun observeCoinBalance(): Flow<Int> =
        if (userId == null) {
            flowOf(0)
        } else {
            gateway.observeCoinBalance(userId)
                .catch { error ->
                    if (error is CancellationException) throw error
                    emit(0)
                }
        }

    fun requestPurchase(book: BookEntity) {
        if (_isPurchasing.value) return
        _errorMessage.value = null
        _pendingBook.value = book
    }

    fun cancelPurchase() {
        if (_isPurchasing.value) return
        _errorMessage.value = null
        _pendingBook.value = null
    }

    suspend fun confirmPurchase(): BookPurchaseResult? {
        if (_isPurchasing.value) return null
        val book = _pendingBook.value ?: return null
        val bookId = book.id ?: return BookPurchaseResult.BookNotFound
        val activeUserId = userId ?: run {
            _errorMessage.value = "Please log in to purchase books."
            return BookPurchaseResult.UserNotFound
        }

        _isPurchasing.value = true
        _errorMessage.value = null
        return try {
            val result = gateway.purchaseBook(activeUserId, bookId)
            when (result) {
                is BookPurchaseResult.Success -> {
                    _pendingBook.value = null
                    _errorMessage.value = null
                }
                is BookPurchaseResult.AlreadyOwned,
                is BookPurchaseResult.FreeBook -> {
                    _pendingBook.value = null
                    _errorMessage.value = null
                }
                is BookPurchaseResult.InsufficientCoins -> {
                    val missing = BookPurchaseRules.shortfall(result.balance, result.required)
                    _errorMessage.value =
                        "Insufficient coins. You need $missing more coins to unlock this book."
                }
                BookPurchaseResult.BookNotFound -> {
                    _errorMessage.value = "This book is no longer available."
                }
                BookPurchaseResult.UserNotFound -> {
                    _errorMessage.value = "Could not verify your account. Please try again."
                }
                is BookPurchaseResult.Failed -> {
                    _errorMessage.value = result.message
                }
            }
            result
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            val failure = BookPurchaseResult.Failed(
                "Purchase failed. Your coins were not deducted. Please try again."
            )
            _errorMessage.value = failure.message
            failure
        } finally {
            _isPurchasing.value = false
        }
    }
}

class BookPurchaseViewModel(
    application: Application,
    userId: Long?
) : AndroidViewModel(application) {

    private val coordinator = BookPurchaseCoordinator(
        userId = userId,
        gateway = RoomBookPurchaseGateway(AppDatabase.get(application))
    )

    val unlockedBookIds: StateFlow<Set<Long>> = coordinator.observeUnlockedBookIds()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptySet()
        )

    val coinBalance: StateFlow<Int> = coordinator.observeCoinBalance()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = 0
        )

    val pendingBook: StateFlow<BookEntity?> = coordinator.pendingBook
    val isPurchasing: StateFlow<Boolean> = coordinator.isPurchasing
    val errorMessage: StateFlow<String?> = coordinator.errorMessage

    fun isLocked(book: BookEntity): Boolean {
        val isOwned = book.id != null && book.id in unlockedBookIds.value
        return BookPurchaseRules.isLocked(book.price, isOwned)
    }

    fun requestPurchase(book: BookEntity) {
        coordinator.requestPurchase(book)
    }

    fun cancelPurchase() {
        coordinator.cancelPurchase()
    }

    fun confirmPurchase(onPurchased: (BookPurchaseResult.Success) -> Unit) {
        viewModelScope.launch {
            when (val result = coordinator.confirmPurchase()) {
                is BookPurchaseResult.Success -> onPurchased(result)
                is BookPurchaseResult.Failed -> {
                    Log.e("BookPurchaseViewModel", "Book purchase failed: ${result.message}")
                }
                else -> Unit
            }
        }
    }

    companion object {
        fun factory(context: Context, userId: Long?) = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                require(modelClass == BookPurchaseViewModel::class.java)
                return BookPurchaseViewModel(context.applicationContext as Application, userId) as T
            }
        }
    }
}
