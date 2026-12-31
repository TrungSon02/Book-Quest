package data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BookPurchaseRulesTest {

    @Test
    fun freeBookIsNeverLocked() {
        assertFalse(BookPurchaseRules.isLocked(price = 0, isOwned = false))
        assertFalse(BookPurchaseRules.isLocked(price = 0, isOwned = true))
    }

    @Test
    fun paidBookIsLockedOnlyWhenNotOwned() {
        assertTrue(BookPurchaseRules.isLocked(price = 150, isOwned = false))
        assertFalse(BookPurchaseRules.isLocked(price = 150, isOwned = true))
    }

    // AC-partial: UC-010/AC-13
    @Test
    fun canAffordAndShortfallCalculateCorrectly() {
        assertTrue(BookPurchaseRules.canAfford(coinBalance = 150, price = 150))
        assertTrue(BookPurchaseRules.canAfford(coinBalance = 200, price = 150))
        assertFalse(BookPurchaseRules.canAfford(coinBalance = 149, price = 150))
        assertFalse(BookPurchaseRules.canAfford(coinBalance = 0, price = 0))

        assertEquals(0, BookPurchaseRules.shortfall(coinBalance = 200, price = 150))
        assertEquals(0, BookPurchaseRules.shortfall(coinBalance = 150, price = 150))
        assertEquals(45, BookPurchaseRules.shortfall(coinBalance = 105, price = 150))
    }

    // AC-partial: UC-010/AC-2
    @Test
    fun transactionDescriptionIncludesBookTitle() {
        assertEquals(
            "Purchased book: Dune",
            BookPurchaseRules.transactionDescription("Dune")
        )
    }
}
