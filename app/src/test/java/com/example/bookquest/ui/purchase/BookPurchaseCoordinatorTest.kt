package com.example.bookquest.ui.purchase

import data.BookPurchaseResult
import data.entity.BookEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BookPurchaseCoordinatorTest {

    private val lockedBook = BookEntity(
        id = 21L,
        author = "Frank Herbert",
        title = "Dune",
        description = "Sci-fi classic",
        level = "C1",
        wordCount = 188000,
        coverPath = "book_data/covers/21-dune.jpg",
        publicationDate = "1965",
        createdAt = "2026-12-22 00:00:00",
        price = 200
    )

    // AC: UC-010/AC-12
    // AC-partial: UC-010/AC-1
    @Test
    fun uc010_ac1_ac12_requestAndCancelLeavesBalanceAndOwnershipUnchanged() = runBlocking {
        val gateway = FakeBookPurchaseGateway(initialBalance = 300)
        val coordinator = BookPurchaseCoordinator(userId = 1L, gateway = gateway)

        coordinator.requestPurchase(lockedBook)
        assertEquals(lockedBook, coordinator.pendingBook.value)

        coordinator.cancelPurchase()
        assertNull(coordinator.pendingBook.value)
        assertNull(coordinator.errorMessage.value)
        assertEquals(300, gateway.balance.value)
        assertTrue(gateway.unlockedIds.value.isEmpty())
    }

    // AC-partial: UC-010/AC-2
    @Test
    fun uc010_ac2_confirmPurchaseWithSufficientCoinsUnlocksBookAndDeductsCoins() = runBlocking {
        val gateway = FakeBookPurchaseGateway(initialBalance = 250)
        val coordinator = BookPurchaseCoordinator(userId = 1L, gateway = gateway)

        coordinator.requestPurchase(lockedBook)
        val result = coordinator.confirmPurchase()

        assertTrue(result is BookPurchaseResult.Success)
        val success = result as BookPurchaseResult.Success
        assertEquals(21L, success.bookId)
        assertEquals(200, success.pricePaid)
        assertEquals(50, success.newBalance)
        assertNull(coordinator.pendingBook.value)
        assertNull(coordinator.errorMessage.value)
        assertEquals(setOf(21L), coordinator.observeUnlockedBookIds().first())
        assertEquals(50, coordinator.observeCoinBalance().first())
    }

    // AC-partial: UC-010/AC-13
    @Test
    fun uc010_ac13_insufficientCoinsBlocksPurchaseAndKeepsDialogWithError() = runBlocking {
        val gateway = FakeBookPurchaseGateway(initialBalance = 120)
        val coordinator = BookPurchaseCoordinator(userId = 1L, gateway = gateway)

        coordinator.requestPurchase(lockedBook)
        val result = coordinator.confirmPurchase()

        assertTrue(result is BookPurchaseResult.InsufficientCoins)
        assertEquals(lockedBook, coordinator.pendingBook.value)
        assertNotNull(coordinator.errorMessage.value)
        assertTrue(coordinator.errorMessage.value!!.contains("80"))
        assertEquals(120, gateway.balance.value)
        assertTrue(gateway.unlockedIds.value.isEmpty())
    }

    // AC-partial: UC-010/AC-14
    @Test
    fun uc010_ac14_duplicatePurchaseDoesNotDeductCoinsAgain() = runBlocking {
        val gateway = FakeBookPurchaseGateway(initialBalance = 500, initialOwned = listOf(21L))
        val coordinator = BookPurchaseCoordinator(userId = 1L, gateway = gateway)

        coordinator.requestPurchase(lockedBook)
        val result = coordinator.confirmPurchase()

        assertTrue(result is BookPurchaseResult.AlreadyOwned)
        assertEquals(500, gateway.balance.value)
        assertNull(coordinator.pendingBook.value)
    }

    // AC-partial: UC-010/AC-15
    @Test
    fun uc010_ac15_purchaseFailurePreservesStateAndAllowsRetry() = runBlocking {
        val gateway = FakeBookPurchaseGateway(initialBalance = 300, failNext = true)
        val coordinator = BookPurchaseCoordinator(userId = 1L, gateway = gateway)

        coordinator.requestPurchase(lockedBook)
        val failed = coordinator.confirmPurchase()

        assertTrue(failed is BookPurchaseResult.Failed)
        assertEquals(lockedBook, coordinator.pendingBook.value)
        assertNotNull(coordinator.errorMessage.value)
        assertFalse(coordinator.isPurchasing.value)
        assertEquals(300, gateway.balance.value)
        assertTrue(gateway.unlockedIds.value.isEmpty())

        // Retry succeeds cleanly
        val retry = coordinator.confirmPurchase()
        assertTrue(retry is BookPurchaseResult.Success)
        assertNull(coordinator.pendingBook.value)
        assertNull(coordinator.errorMessage.value)
        assertEquals(100, gateway.balance.value)
        assertEquals(listOf(21L), gateway.unlockedIds.value)
    }

    private class FakeBookPurchaseGateway(
        initialBalance: Int,
        initialOwned: List<Long> = emptyList(),
        private var failNext: Boolean = false
    ) : BookPurchaseGateway {
        val balance = MutableStateFlow(initialBalance)
        val unlockedIds = MutableStateFlow(initialOwned)

        override fun observeUnlockedBookIds(userId: Long): Flow<List<Long>> = unlockedIds
        override fun observeCoinBalance(userId: Long): Flow<Int> = balance

        override suspend fun purchaseBook(userId: Long, bookId: Long): BookPurchaseResult {
            if (failNext) {
                failNext = false
                throw RuntimeException("Simulated database failure")
            }
            if (bookId in unlockedIds.value) {
                return BookPurchaseResult.AlreadyOwned(bookId)
            }
            val price = 200
            if (balance.value < price) {
                return BookPurchaseResult.InsufficientCoins(required = price, balance = balance.value)
            }
            balance.value -= price
            unlockedIds.value = unlockedIds.value + bookId
            return BookPurchaseResult.Success(
                bookId = bookId,
                bookTitle = "Dune",
                pricePaid = price,
                newBalance = balance.value
            )
        }
    }
}
