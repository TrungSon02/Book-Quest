package com.example.bookquest.e2e

import androidx.compose.ui.test.*
import org.junit.Test

class AccountFlowTest : AppTestBase() {

    // AC: UC-001/AC-2
    // AC-partial: UC-001/AC-1
    @Test fun preferencesAreAskedOnceThenLoginOpensHome() {
        registerToHome()
        openAccount()
        click("Sign out")
        type("Username or Email", name)
        type("Password", password)
        click("Log in")
        see("Search books, authors...")
    }

    // AC: UC-002/AC-1, UC-002/AC-5
    @Test fun preferencePageShowsChoicesAndRejectsMissingOnes() {
        register()
        listOf("A1 · Beginner", "C2 · Proficient", "Fantasy", "21-Day Habit Formation Mode")
            .forEach { see(it) }
        click("Continue")
        see("Please select an English level")
        see("Please select at least one preferred genre")
    }

    // AC: UC-002/AC-6
    @Test fun aFailedSaveShowsAnErrorAndCanBeRetried() {
        register()
        val db = database.openHelper.writableDatabase
        db.execSQL("CREATE TRIGGER fail_pref BEFORE UPDATE ON users BEGIN SELECT RAISE(ABORT,'test'); END")
        try {
            choosePreferences()
            see("Preferences could not be saved")
        } finally {
            db.execSQL("DROP TRIGGER fail_pref")
        }
        click("Continue")
        click("Got it")
        see("Search books, authors...")
    }

    // AC: UC-012/AC-2, UC-012/AC-4
    @Test fun accountDetailsNeedTheCurrentPassword() {
        registerToHome()
        openAccount()
        click("Account information")
        type("Password", "wrong-password")
        click("Confirm")
        see("Incorrect password")
        type("Password", password)
        click("Confirm")
        see("Save Changes")
        see(name)
        see(email)
    }

    // The password field is not changed here
    // AC-partial: UC-012/AC-3
    @Test fun changedDetailsAreSavedAndTheUserStaysLoggedIn() {
        registerToHome()
        openAccount()
        click("Account information")
        type("Password", password)
        click("Confirm")
        type("Username", "${name}x")
        click("Save Changes")
        see("Account information updated")
    }

    // AC: UC-012/AC-7, UC-012/AC-9, UC-012/AC-10
    @Test fun savedPreferencesAreShownAndOnlyValidChangesAreSaved() {
        registerToHome()
        openAccount()
        click("Reading preferences")
        waitFor(hasText("Fiction") and isSelected())
        waitFor(hasText("B1 · Intermediate") and isSelected())
        click("Continue")
        see("Account information")
        gone("Reading preferences updated")

        click("Reading preferences")
        waitFor(hasText("Fiction") and isSelected())
        click("Fiction")
        click("Continue")
        see("Please select at least one preferred genre")
    }

    // AC: UC-008/AC-1
    @Test fun habitProgressShowsStageAndDay() {
        registerToHome(habit = true)
        openAccount()
        see("Stage 1 of 3")
        see("of 7")
    }

    // AC: UC-013/AC-3
    @Test fun aNewAccountHasNoTransactions() {
        registerToHome()
        openAccount()
        click("Coin transaction history")
        see("No transactions yet.")
    }

    // AC-partial: UC-013/AC-2
    @Test fun aTransactionShowsItsAmountAndReason() {
        registerToHome()
        kotlinx.coroutines.runBlocking { database.rewardDao().earnCoins(userId, 15, "Test reward") }
        openAccount()
        click("Coin transaction history")
        see("Test reward")
        see("+15")
    }

    // AC: UC-011/AC-1
    @Test fun theDefaultReminderTimeIsFivePm() {
        registerToHome()
        openAccount()
        click("Reading reminder settings")
        see("17:00")
    }
}
