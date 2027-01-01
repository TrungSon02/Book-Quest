package com.example.bookquest.e2e

import androidx.compose.ui.test.*
import data.StreakRules
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class AccountGapsTest : AppTestBase() {

    private fun user() = runBlocking { database.userDao().getUserById(userId)!! }
    private fun signOut() {
        openAccount()
        click("Sign out")
        see("Username or Email")
    }

    private fun logIn(who: String, secret: String) {
        type("Username or Email", who)
        type("Password", secret)
        click("Log in")
    }

    private fun openAccountInfo() {
        openAccount()
        click("Account information")
        type("Password", password)
        click("Confirm")
        see("Save Changes")
    }

    private fun sql(statement: String) = database.openHelper.writableDatabase.execSQL(statement)

    // AC: UC-001/AC-1, UC-001/AC-5
    @Test fun anAccountIsStoredHashedAndLoginGoesWherePreferencesAllow() {
        register()
        assertEquals(email, user().email)
        assertNotEquals(password, user().passwordHash)
        choosePreferences()
        click("Got it")
        signOut()
        logIn(email, password)
        see("Search books, authors...")
    }

    // AC: UC-002/AC-3, UC-002/AC-4, UC-012/AC-8
    @Test fun preferencesAreSavedShownAgainAndCanBeChanged() {
        registerToHome()
        assertEquals("B1", user().englishLevel)
        assertFalse(user().habit21dEnabled)
        openAccount()
        click("Reading preferences")
        waitFor(hasText("Fiction") and isSelected())
        click("C1 · Advanced")
        click("Continue")
        see("Reading preferences updated")
        assertEquals("C1", user().englishLevel)
    }

    // AC: UC-012/AC-1, UC-012/AC-17
    @Test fun theAccountPageShowsEverythingAndSignOutEndsTheSession() {
        registerToHome()
        runBlocking { database.rewardDao().earnCoins(userId, 777, "Test reward") }
        openAccount()
        listOf("777", "Account information", "Reading preferences", "Reading statistics", "Shop",
            "Coin transaction history", "Reading reminder settings", "Sign out").forEach { see(it) }
        click("Sign out")
        see("Username or Email")
        gone("Search books, authors...")
    }

    // AC: UC-012/AC-3
    @Test fun usernameEmailAndPasswordCanAllBeChanged() {
        registerToHome()
        val id = userId
        openAccountInfo()
        type("Username", "${name}x")
        type("Email", "${name}x@test.com")
        type("New password", "newpass99")
        click("Save Changes")
        see("Account information updated")
        val changed = runBlocking { database.userDao().getUserById(id)!! }
        assertEquals("${name}x", changed.username)
        assertEquals("${name}x@test.com", changed.email)
        click("Sign out")
        logIn("${name}x", "newpass99")
        see("Search books, authors...")
    }

    // AC: UC-012/AC-5
    @Test fun invalidOrTakenDetailsAreRejected() {
        runBlocking {
            database.userDao().insertUser(data.entity.UserEntity(username = "taken$name",
                email = "taken$email", passwordHash = "x", englishLevel = "B1"))
        }
        registerToHome()
        openAccountInfo()
        type("Username", "taken$name")
        click("Save Changes")
        see("This username is already taken")
        type("Username", name)
        type("Email", "taken$email")
        click("Save Changes")
        see("This email is already registered")
        type("Email", "not-an-email")
        see("Please enter a valid email address")
        assertEquals(email, user().email)
    }

    // AC: UC-012/AC-12
    @Test fun aFailedAccountSaveShowsAnErrorAndKeepsTheOldDetails() {
        registerToHome()
        openAccountInfo()
        type("Email", "new$email")
        sql("CREATE TRIGGER fail_account BEFORE UPDATE ON users BEGIN SELECT RAISE(ABORT,'test'); END")
        try {
            click("Save Changes")
            see("Account information could not be saved")
        } finally {
            sql("DROP TRIGGER fail_account")
        }
        assertEquals(email, user().email)
    }

    // AC: UC-013/AC-2
    @Test fun eachTransactionShowsDescriptionSignedAmountAndDate() {
        registerToHome()
        runBlocking {
            database.rewardDao().earnCoins(userId, 40, "Test reward")
            database.rewardDao().buySaver(userId, 25)
        }
        openAccount()
        click("Coin transaction history")
        see("Test reward")
        see("+40")
        see("-25")
        waitFor(hasText(java.time.LocalDate.now().year.toString(), substring = true))
    }

    // AC: UC-013/AC-4
    @Test fun aFailureToLoadTheHistoryShowsAnError() {
        registerToHome()
        openAccount()
        sql("ALTER TABLE coin_transactions RENAME TO hidden_transactions")
        try {
            click("Coin transaction history")
            see("Could not load your transaction history.")
        } finally {
            sql("ALTER TABLE hidden_transactions RENAME TO coin_transactions")
        }
    }

    // AC: UC-014/AC-2
    @Test fun todaysChallengeIsShownBetweenTheCoinsAndTheAccountEntries() {
        registerToHome()
        runBlocking { database.rewardDao().earnCoins(userId, 777, "Test reward") }
        val today = StreakRules.today(user().timezone).toString()
        val challenge = runBlocking { database.challengeDao().observeToday(userId, today).first()!!.challenge }
        openAccount()
        see(challenge.name)
        see("coins")
        fun top(text: String) = compose.onAllNodes(hasText(text, substring = true)).onFirst()
            .fetchSemanticsNode().positionInRoot.y
        assertTrue(top("777") < top(challenge.name))
        assertTrue(top(challenge.name) < top("Account information"))
    }
}
