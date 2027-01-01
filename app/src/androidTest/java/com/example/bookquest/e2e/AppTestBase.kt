package com.example.bookquest.e2e

import android.content.Context
import android.os.Build
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.core.app.ApplicationProvider
import androidx.test.platform.app.InstrumentationRegistry
import com.example.bookquest.MainActivity
import com.example.bookquest.ui.reading.GeneratedQuiz
import com.example.bookquest.ui.reading.QuizApi
import com.example.bookquest.ui.reading.ReadingQuestion
import data.AppDatabase
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.rules.ExternalResource

// Drives the real app. Every test registers its own user, so tests do not affect each other.
abstract class AppTestBase {
    protected val context: Context = ApplicationProvider.getApplicationContext()
    protected val database get() = AppDatabase.get(context)

    // Granted before the app starts, so the system permission dialog never covers it
    @get:Rule(order = 0)
    val notifications = object : ExternalResource() {
        override fun before() {
            QuizApi.fake = {
                GeneratedQuiz("fake", ReadingQuestion("Question?", listOf("a", "b", "c", "d"), 0, "a"))
            }
            if (Build.VERSION.SDK_INT >= 33) {
                InstrumentationRegistry.getInstrumentation().uiAutomation
                    .grantRuntimePermission(context.packageName, "android.permission.POST_NOTIFICATIONS")
            }
        }

        override fun after() {
            QuizApi.fake = null
        }
    }

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<MainActivity>()

    protected val name = "u${System.nanoTime()}"
    protected val email get() = "$name@test.com"
    protected val password = "pass1234"

    protected val userId: Long
        get() = runBlocking { database.userDao().getUserByUsernameOrEmail(name)!!.id!! }

    protected fun waitFor(matcher: SemanticsMatcher) = compose.waitUntil(20_000) {
        compose.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty()
    }

    protected fun see(text: String) = waitFor(hasText(text, substring = true))

    protected fun gone(text: String) =
        compose.onAllNodes(hasText(text, substring = true)).assertCountEquals(0)

    // Calls the click action directly, so screen size and the keyboard do not matter
    protected fun click(matcher: SemanticsMatcher) {
        waitFor(matcher and hasClickAction())
        compose.onAllNodes(matcher and hasClickAction()).onFirst()
            .performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
    }

    protected fun click(text: String) = click(hasText(text))
    protected fun clickIcon(description: String) = click(hasContentDescription(description))

    protected fun type(label: String, value: String) {
        waitFor(hasText(label) and hasSetTextAction())
        compose.onNode(hasText(label) and hasSetTextAction()).performTextReplacement(value)
    }

    protected fun register() {
        click("Sign up")
        see("Already have an account?")
        type("Email", email)
        type("Username", name)
        type("Password", password)
        click("Sign up")
        see("Reading preferences")
        see("Fiction")
    }

    protected fun choosePreferences(habit: Boolean = false) {
        click("Fiction")
        click("B1 · Intermediate")
        if (!habit) click(hasText("21-Day Habit Formation Mode"))
        click("Continue")
    }

    protected fun registerToHome(habit: Boolean = false) {
        register()
        choosePreferences(habit)
        click("Got it") // today's new challenge
        see("Search books, authors...")
    }

    protected fun openTab(index: Int) {
        val tab = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab)
        waitFor(tab)
        compose.onAllNodes(tab)[index].performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
    }

    protected fun openAccount() = openTab(1)

    protected fun search(query: String) {
        waitFor(hasSetTextAction())
        compose.onNode(hasSetTextAction()).performTextReplacement(query)
        compose.waitForIdle()
    }
}
