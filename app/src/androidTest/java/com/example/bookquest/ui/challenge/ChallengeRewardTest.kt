package com.example.bookquest.ui.challenge

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import data.AppDatabase
import data.ChallengeSessionHooks
import data.StreakRules
import data.entity.UserEntity
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ChallengeRewardTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val database = AppDatabase.get(context)
    private val today = StreakRules.today("UTC").toString()

    private fun userWithChallenge(challengeId: Long): Long = runBlocking {
        val name = "c${System.nanoTime()}"
        val id = database.userDao().insertUser(UserEntity(username = name, email = "$name@test.com",
            passwordHash = "x", englishLevel = "B1", timezone = "UTC"))
        database.openHelper.writableDatabase.execSQL(
            "INSERT INTO user_daily_challenges (user_id, challenge_id, assigned_date, progress, is_completed) " +
                "VALUES ($id, $challengeId, '$today', 0, 0)")
        id
    }

    private fun completed(id: Long): Int = database.openHelper.readableDatabase
        .query("SELECT is_completed FROM user_daily_challenges WHERE user_id = $id")
        .use { it.moveToFirst(); it.getInt(0) }

    private fun session(id: Long, endedAt: String) = data.ReadingSessionSnapshot(
        userId = id, bookId = 1, startedAt = "$today 10:00:00", endedAt = endedAt, wordsRead = 0)

    // AC: UC-014/AC-5
    // The 15 minutes are given as start and end times instead of waiting
    @Test fun oneSessionOfFifteenMinutesCompletesTheChallenge() = runBlocking {
        val id = userWithChallenge(3)
        val hooks = ChallengeSessionHooks(database.challengeDao())
        hooks.onSessionSaved(session(id, "$today 10:14:59"))
        assertEquals(0, completed(id))
        hooks.onSessionSaved(session(id, "$today 10:15:00"))
        assertEquals(1, completed(id))
    }

    // AC: UC-014/AC-11
    @Test fun aFailedChallengeRewardShowsAnError() {
        val id = userWithChallenge(1)
        val db = database.openHelper.writableDatabase
        val messages = mutableListOf<Pair<String, Boolean>>()
        db.execSQL("CREATE TRIGGER fail_challenge BEFORE INSERT ON coin_transactions BEGIN SELECT RAISE(ABORT,'test'); END")
        try {
            InstrumentationRegistry.getInstrumentation().runOnMainSync {
                val model = ChallengeViewModel(context as Application)
                repeat(3) {
                    model.onQuestionAnswered(id, true) { message, isError -> messages += message to isError }
                }
            }
            Thread.sleep(3_000)
        } finally {
            db.execSQL("DROP TRIGGER fail_challenge")
        }
        assertTrue(messages.any { it.second })
        assertEquals(0, completed(id))
    }
}
