package com.example.bookquest.e2e

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import com.example.bookquest.ui.browse.RecommendationRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.*
import org.junit.Test

class BookGapsTest : AppTestBase() {

    private fun ranking() = runBlocking {
        withTimeout(20_000) {
            RecommendationRepository(context, userId).observeRanking().first { it.ids != null }.ids!!
        }
    }

    // AC: UC-003/AC-2
    @Test fun theRankingFollowsTheUsersGenresAndLevel() {
        registerToHome()
        val before = ranking()
        runBlocking {
            val db = database.openHelper.readableDatabase
            val business = db.query("SELECT genre_id FROM genres WHERE genre_name <> 'Fiction' LIMIT 1")
                .use { it.moveToFirst(); it.getLong(0) }
            database.preferenceDao().savePreferences(userId, "C2", false, listOf(business))
        }
        assertNotEquals(before, ranking())
    }

    // AC: UC-003/AC-4
    @Test fun turningRecommendationsBackOnRestoresTheRankedOrder() {
        registerToHome()
        fun shown(): List<String> {
            compose.waitForIdle()
            return compose.onAllNodes(hasClickAction() and hasAnyAncestor(hasScrollToIndexAction()))
                .fetchSemanticsNodes().take(2).map { node ->
                    node.config.getOrElse(SemanticsProperties.Text) { emptyList() }.joinToString { it.text }
                }
        }
        compose.waitUntil(20_000) { shown().isNotEmpty() }
        val ranked = shown()
        click("Recommended")
        compose.onNode(hasText("Recommended")).assertIsNotSelected()
        click("Recommended")
        compose.onNode(hasText("Recommended")).assertIsSelected()
        compose.waitUntil(20_000) { shown() == ranked }
    }

    private fun readAndReturn(author: String, title: String) {
        search(author)
        // The Continue section can push the result off screen, so scroll the grid to it
        compose.waitUntil(20_000) {
            runCatching {
                compose.onAllNodes(hasScrollToIndexAction()).onFirst()
                    .performScrollToNode(hasText(title) and hasClickAction())
            }.isSuccess
        }
        click(title)
        waitFor(hasContentDescription("Next page"))
        waitFor(hasText("Page ", substring = true))
        clickIcon("Next page")
        clickIcon("Back to home")
        waitFor(hasScrollToIndexAction())
        compose.onAllNodes(hasScrollToIndexAction()).onFirst().performScrollToIndex(0)
        see("Continue Your Quest!")
    }

    private fun remove(title: String) = hasContentDescription("Remove $title from Continue Your Quest")

    // AC: UC-005/AC-1, UC-005/AC-2, UC-005/AC-7, UC-005/AC-8
    @Test fun readBooksAreListedNewestFirstAndCanBeCleared() {
        registerToHome()
        readAndReturn("Tolkien", "The Hobbit")
        Thread.sleep(1_500) // times are saved to the second
        readAndReturn("James Clear", "Atomic Habits")
        search("")
        compose.onAllNodes(hasScrollToIndexAction()).onFirst().performScrollToIndex(0)
        // The row keeps its scroll position, so go to its start before checking the order
        val row = compose.onAllNodes(hasScrollToIndexAction())[1]
        row.performScrollToIndex(0)
        waitFor(remove("Atomic Habits"))
        val newest = compose.onNode(remove("Atomic Habits")).fetchSemanticsNode().positionInRoot.x
        val older = compose.onAllNodes(remove("The Hobbit")).fetchSemanticsNodes().firstOrNull()
        // If the older card is not built at all, it is further right
        if (older != null) assertTrue(newest < older.positionInRoot.x)
        else row.performScrollToNode(remove("The Hobbit"))
        row.performScrollToIndex(0)
        click(remove("Atomic Habits"))
        click("Remove")
        waitFor(remove("The Hobbit"))
        compose.waitUntil(10_000) {
            compose.onAllNodes(remove("Atomic Habits")).fetchSemanticsNodes().isEmpty()
        }
    }

    // AC: UC-005/AC-5
    // Closing the screen and starting it again stands in for closing the app
    @Test fun progressSurvivesClosingTheApp() {
        registerToHome()
        search("Tolkien")
        click("The Hobbit")
        val label = hasText("Page ", substring = true) and hasText(" / ", substring = true)
        waitFor(label)
        clickIcon("Next page")
        compose.waitUntil(10_000) {
            runBlocking { database.readingDao().getReadingProgress(userId, 6) }?.progressPercent?.let { it > 0 } == true
        }
        fun page() = compose.onNode(label).fetchSemanticsNode()
            .config[androidx.compose.ui.semantics.SemanticsProperties.Text].joinToString { it.text }
        val before = page()
        compose.activityRule.scenario.close()
        androidx.test.core.app.ActivityScenario.launch(com.example.bookquest.MainActivity::class.java).use {
            type("Username or Email", name)
            type("Password", password)
            click("Log in")
            search("Tolkien")
            click("The Hobbit")
            waitFor(label)
            assertEquals(before, page())
        }
    }

    // AC: UC-010/AC-1
    @Test fun aLockedBookShowsTitlePriceBalanceAndBothButtons() {
        registerToHome()
        search("Herbert")
        click("Dune")
        listOf("Unlock Popular Book", "Dune", "Price", "Your balance", "0 coins", "Confirm", "Cancel")
            .forEach { see(it) }
    }

    // AC: UC-010/AC-15
    @Test fun aFailedPurchaseShowsAnErrorAndTakesNothing() {
        registerToHome()
        runBlocking { database.rewardDao().earnCoins(userId, 5000, "Test reward") }
        val db = database.openHelper.writableDatabase
        search("Herbert")
        click("Dune")
        db.execSQL("CREATE TRIGGER fail_buy BEFORE INSERT ON coin_transactions BEGIN SELECT RAISE(ABORT,'test'); END")
        try {
            click("Confirm")
            Thread.sleep(2_000)
            see("Unlock Popular Book")
            waitFor(hasText("fail", substring = true, ignoreCase = true)
                or hasText("could not", substring = true, ignoreCase = true))
        } finally {
            db.execSQL("DROP TRIGGER fail_buy")
        }
        assertEquals(5000, runBlocking { database.userDao().getUserById(userId)!!.coinBalance })
    }
}
