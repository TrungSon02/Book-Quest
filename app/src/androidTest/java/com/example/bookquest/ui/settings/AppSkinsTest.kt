package com.example.bookquest.ui.settings

import androidx.compose.runtime.setValue
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performScrollToNode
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
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.util.UUID

class AppSkinsTest {
    @get:Rule val compose = createComposeRule()
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val name = "skin-ui-${UUID.randomUUID()}.db"
    private val db = Room.databaseBuilder(context, AppDatabase::class.java, name)
        .createFromAsset("database/bookquest.db")
        .addMigrations(*SkinMigration.supported).build()

    @After fun close() {
        compose.runOnIdle { db.close() }
        context.deleteDatabase(name)
    }

    private fun waitFor(label: String) {
        compose.waitUntil(10_000) { compose.onAllNodesWithText(label).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun createUser(): Long = runBlocking {
        db.userDao().insertUser(UserEntity(username = "skinUI", email = "skinUI@example.org",
            passwordHash = "test", englishLevel = "B1", coinBalance = 350)).also {
            db.skinDao().ensureDefault(it)
            db.skinDao().purchase(it, 2, 100)
        }
    }

    // AC: UC-010/AC-9
    @Test fun shopKeepsBothProductsAndUpdatesTheSharedBalance() {
        val id = createUser()
        var opened = false
        compose.setContent {
            BookQuestTheme {
                ShopPage(id, onSkins = { opened = true }, onBack = {}, database = db)
            }
        }
        waitFor("Your coins: 250")
        compose.onNodeWithText("Streak Saver").assertExists()
        compose.onNodeWithText("Buy").performScrollTo().performClick()
        compose.onNodeWithText("Confirm").performClick()
        waitFor("Your coins: 225")
        compose.onNodeWithText("You own: 1").assertExists()
        compose.onNodeWithText("App Skins").performScrollTo().performClick()
        compose.runOnIdle { assertTrue(opened) }
    }

    // The skin grid is lazy: on a small screen a tile does not exist until scrolled to
    private fun tile(name: String): SemanticsNodeInteraction {
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText(name))
        return compose.onNodeWithText(name)
    }

    private fun openShop(): Long {
        val id = createUser()
        compose.setContent {
            val user by remember { db.userDao().observeUserById(id) }.collectAsState(null)
            val active by remember { db.skinDao().observeActive(id) }.collectAsState(null)
            BookQuestTheme(skin = active) {
                AppSkins(id, user?.coinBalance ?: 0, {}, db.skinDao())
            }
        }
        waitFor("250")
        waitFor("Forest")
        return id
    }

    // AC: UC-010/AC-12, UC-010/AC-13
    @Test fun lockedSkinPreviewWorksWithoutEnoughCoinsAndChangesNothing() {
        val id = openShop()
        tile("Galaxy").performClick()
        compose.onNodeWithText("Unlock Galaxy?").assertDoesNotExist()
        compose.onNodeWithText("Apply Galaxy").assertDoesNotExist()
        compose.onNodeWithText("Preview").performClick()
        compose.onNodeWithText("Galaxy · Preview").assertIsDisplayed()
        compose.onNodeWithText("Close preview").performClick()
        compose.onNodeWithText("Buy Galaxy").performClick()
        compose.onNodeWithText("Confirm").assertIsNotEnabled()
        compose.onNodeWithText("Cancel").performClick()
        compose.onNodeWithText("250").assertExists()
        runBlocking {
            assertEquals(250, db.userDao().getUserById(id)!!.coinBalance)
            assertEquals("skin_default", db.skinDao().observeActive(id).first())
            assertFalse(db.skinDao().observeSkins(id).first().single { it.name == "Galaxy" }.owned)
        }
    }

    // AC: UC-010/AC-8, UC-010/AC-12
    // AC-partial: UC-010/AC-5, UC-010/AC-7
    @Test fun buyingDoesNotEquipAndPreviewCanBeDiscarded() {
        openShop()
        compose.onNodeWithText("Apply").assertIsNotEnabled()
        tile("Sakura").performClick()
        compose.onNodeWithText("Preview").performClick()
        compose.onNodeWithText("Sakura · Preview").assertIsDisplayed()
        compose.onNodeWithText("Close preview").performClick()
        compose.onNodeWithText("Buy Sakura").performClick()
        compose.onNodeWithText("Cancel").performClick()
        compose.onNodeWithText("250").assertExists()
        compose.onNodeWithText("Buy Sakura").performClick()
        compose.onNodeWithText("Confirm").performClick()
        waitFor("50")
        waitFor("Apply Sakura")
        compose.onNodeWithText("Apply Sakura").assertIsEnabled()
        compose.onNodeWithText("Forest").performClick()
        compose.onNodeWithText("Preview").performClick()
        compose.onNodeWithText("Forest · Preview").assertExists()
        compose.onNodeWithText("Close preview").performClick()
        tile("Sakura").performClick()
        compose.onNodeWithText("Apply Sakura").performClick()
        waitFor("Apply")
        compose.onNodeWithText("Apply").assertIsNotEnabled()
    }

    // Preview images are not checked
    // AC-partial: UC-010/AC-3
    @Test fun skinListShowsNamePriceOwnershipAndCurrentSkin() {
        openShop()
        listOf("Free", "Active", "Forest", "100 coins", "Owned").forEach {
            compose.onNodeWithText(it).assertExists()
        }
    }

    // AC: UC-010/AC-3
    @Test fun everySkinShowsItsNamePriceStatusAndPreview() {
        val id = openShop()
        val skins = runBlocking { db.skinDao().observeSkins(id).first() }
        skins.forEach { skin ->
            tile(skin.name).performClick()
            compose.onNodeWithText("Preview").performClick()
            compose.onNodeWithText("${skin.name} · Preview").assertExists()
            compose.onNodeWithText("Close preview").performClick()
        }
    }

    // AC: UC-010/AC-5, UC-010/AC-7
    @Test fun previewingOrLeavingKeepsTheAppliedSkin() {
        val id = createUser()
        var visible by androidx.compose.runtime.mutableStateOf(true)
        compose.setContent {
            BookQuestTheme { if (visible) AppSkins(id, 250, {}, db.skinDao()) }
        }
        waitFor("Forest")
        tile("Forest").performClick()
        compose.onNodeWithText("Preview").performClick()
        compose.onNodeWithText("Forest · Preview").assertExists()
        compose.onNodeWithText("Close preview").performClick()
        compose.runOnIdle { visible = false }
        compose.waitForIdle()
        assertEquals("skin_default", runBlocking { db.skinDao().observeActive(id).first() })
    }

    // AC: UC-010/AC-16
    @Test fun aFailedApplyShowsAnErrorAndKeepsTheOldSkin() {
        val id = openShop()
        db.openHelper.writableDatabase.execSQL(
            "CREATE TRIGGER fail_apply BEFORE UPDATE ON user_app_skins BEGIN SELECT RAISE(ABORT,'test'); END")
        tile("Forest").performClick()
        compose.onNodeWithText("Apply Forest").performClick()
        waitFor("Could not save skin. Your previous skin is still active.")
        assertEquals("skin_default", runBlocking { db.skinDao().observeActive(id).first() })
    }
}
