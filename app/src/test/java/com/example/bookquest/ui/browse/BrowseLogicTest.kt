package com.example.bookquest.ui.browse

import org.junit.Assert.assertEquals
import org.junit.Test

class BrowseLogicTest {
    private val books = listOf(1L to "Charlie", 2L to "alpha", 3L to "Bravo")
    private fun order(ranked: List<Long>?) =
        orderVisibleBooks(books, ranked, { it.first }, { it.second }).map { it.first }

    // AC: UC-003/AC-3
    @Test fun withoutRankingBooksAreAlphabetical() = assertEquals(listOf(2L, 3L, 1L), order(null))

    // AC-partial: UC-003/AC-2, UC-003/AC-4
    @Test fun rankingDecidesTheOrder() = assertEquals(listOf(3L, 1L, 2L), order(listOf(3L, 1L, 2L)))
}
