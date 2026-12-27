package com.example.bookquest.ui.settings

import android.content.Context
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.bookquest.ui.theme.BookQuestTheme
import data.AppDatabase
import data.SkinMigration
import data.entity.UserEntity
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Rule
import org.junit.Test
import java.util.UUID

class AppSkinsTest {
    @get:Rule val compose = createComposeRule()
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val name = "skin-ui-${UUID.randomUUID()}.db"
    private val db = Room.databaseBuilder(context, AppDatabase::class.java, name)
        .createFromAsset("database/bookquest.db")
        .addMigrations(SkinMigration(8), SkinMigration(9)).build()

    @After fun close() {
        compose.runOnIdle { db.close() }
        context.deleteDatabase(name)
    }

    private fun waitFor(label: String) {
        compose.waitUntil(10_000) { compose.onAllNodesWithText(label).fetchSemanticsNodes().isNotEmpty() }
    }

    @Test fun buyingDoesNotEquipAndPreviewCanBeDiscarded() {
        val id = runBlocking {
            db.userDao().insertUser(UserEntity(username = "skinUI", email = "skinUI@example.org",
                passwordHash = "test", englishLevel = "B1", coinBalance = 350)).also {
                db.skinDao().ensureDefault(it)
                db.skinDao().purchase(it, 2, 100)
            }
        }
        compose.setContent {
            val user by remember { db.userDao().observeUserById(id) }.collectAsState(null)
            val active by remember { db.skinDao().observeActive(id) }.collectAsState(null)
            BookQuestTheme(skin = active) {
                AppSkins(id, user?.coinBalance ?: 0, {}, db.skinDao())
            }
        }
        waitFor("250")
        waitFor("Forest")
        compose.onNodeWithText("Apply").assertIsNotEnabled()
        compose.onNodeWithText("Sakura").performClick()
        compose.onNodeWithText("Cancel").performClick()
        compose.onNodeWithText("250").assertExists()
        compose.onNodeWithText("Sakura").performClick()
        compose.onNodeWithText("Confirm").performClick()
        waitFor("50")
        compose.onNodeWithText("Apply").assertIsNotEnabled()
        compose.onNodeWithText("Forest").performClick()
        compose.onNodeWithText("Preview").performClick()
        compose.onNodeWithText("Forest · Preview").assertExists()
        compose.onNodeWithText("Close preview").performClick()
        compose.onNodeWithText("Sakura").performClick()
        compose.onNodeWithText("Apply Sakura").performClick()
        waitFor("Apply")
        compose.onNodeWithText("Apply").assertIsNotEnabled()
        compose.onNodeWithText("Galaxy").performClick()
        compose.onNodeWithText("Confirm").assertIsNotEnabled()
        compose.onNodeWithText("Cancel").performClick()
    }
}
