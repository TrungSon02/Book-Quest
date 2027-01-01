package com.example.bookquest.e2e

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class BrowseAndReadFlowTest : AppTestBase() {

    private val hobbit = 6L
    private val pageLabel = hasText("Page ", substring = true) and hasText(" / ", substring = true)
    private val sizeLabel = hasText("%", substring = true)

    private fun textOf(matcher: SemanticsMatcher): String {
        waitFor(matcher)
        return compose.onAllNodes(matcher).onFirst().fetchSemanticsNode()
            .config[SemanticsProperties.Text].joinToString { it.text }
    }

    private fun menuItem(text: String) = click(hasText(text) and hasAnyAncestor(isPopup()))

    private fun openHobbit() {
        search("Tolkien")
        click("The Hobbit")
        waitFor(hasContentDescription("Next page"))
        waitFor(pageLabel)
    }

    // Home keeps its scroll position, so the Continue section can be added above the screen
    private fun scrollHomeToTop() {
        waitFor(hasScrollToIndexAction())
        compose.onAllNodes(hasScrollToIndexAction()).onFirst().performScrollToIndex(0)
        compose.waitForIdle()
    }

    private fun nextPage() {
        val before = textOf(pageLabel)
        clickIcon("Next page")
        compose.waitUntil(20_000) { textOf(pageLabel) != before }
    }

    // AC: UC-003/AC-1, UC-003/AC-5
    @Test fun recommendationsAreOnAndSearchMatchesTitleOrAuthor() {
        registerToHome()
        compose.onNode(hasText("Recommended")).assertIsSelected()
        search("Hobb")
        see("The Hobbit")
        search("Tolkien")
        see("The Hobbit")
        search("zzzz")
        see("No matching books were found.")
    }

    // AC: UC-003/AC-6, UC-003/AC-7
    @Test fun filtersCombineWithSearch() {
        registerToHome()
        click("Genre ▾")
        menuItem("Fantasy")
        click("Level ▾")
        menuItem("B2")
        search("Tolkien")
        see("The Hobbit")
        search("Atomic")
        see("No books match the selected criteria.")
    }

    // AC: UC-003/AC-8
    @Test fun aLockedBookAsksForAPurchase() {
        registerToHome()
        search("Herbert")
        click("Dune")
        see("Unlock Popular Book")
    }

    // AC: UC-004/AC-1, UC-005/AC-3
    @Test fun aNewBookOpensAtTheFirstPage() {
        registerToHome()
        gone("Continue Your Quest!")
        openHobbit()
        see("Page 1 /")
    }

    // AC: UC-004/AC-2
    @Test fun choosingAChapterOpensItsFirstPage() {
        registerToHome()
        openHobbit()
        compose.onNode(hasText("Chapter") and hasClickAction()).performClick()
        waitFor(hasAnyAncestor(isPopup()) and hasClickAction())
        val item = compose.onAllNodes(hasAnyAncestor(isPopup()) and hasClickAction())[1]
        item.performClick()
        see("Page 1 /")
    }

    // AC: UC-005/AC-4, UC-005/AC-6
    @Test fun pageAndTextSizeAreRestored() {
        registerToHome()
        openHobbit()
        nextPage()
        click("A+")
        val size = textOf(sizeLabel)
        val page = textOf(pageLabel)
        clickIcon("Back to home")
        scrollHomeToTop()
        see("Continue Your Quest!")
        click("The Hobbit")
        assertEquals(size, textOf(sizeLabel))
        assertEquals(page, textOf(pageLabel))
    }

    // Closing the whole app is not simulated: the saved row is checked instead
    // AC-partial: UC-005/AC-5
    @Test fun progressIsSavedWithoutLeavingTheReader() {
        registerToHome()
        openHobbit()
        nextPage()
        compose.waitUntil(10_000) {
            val saved = runBlocking { database.readingDao().getReadingProgress(userId, hobbit) }
            saved != null && saved.progressPercent > 0
        }
    }

    // AC: UC-005/AC-9
    @Test fun aClearedBookStartsAgain() {
        registerToHome()
        openHobbit()
        val firstSize = textOf(sizeLabel)
        click("A+")
        assertNotEquals(firstSize, textOf(sizeLabel))
        clickIcon("Back to home")
        scrollHomeToTop()
        clickIcon("Remove The Hobbit from Continue Your Quest")
        click("Remove")
        compose.waitUntil(10_000) {
            runBlocking { database.readingDao().getReadingProgress(userId, hobbit) } == null
        }
        openHobbit()
        see("Page 1 /")
        assertEquals(firstSize, textOf(sizeLabel))
    }
}
