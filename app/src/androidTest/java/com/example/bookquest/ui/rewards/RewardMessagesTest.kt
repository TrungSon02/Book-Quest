package com.example.bookquest.ui.rewards

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import data.AppDatabase
import data.CoinRules
import data.StreakRules
import data.entity.UserEntity
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RewardMessagesTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val database = AppDatabase.get(context)
    private val rewards by lazy {
        lateinit var model: RewardViewModel
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            model = RewardViewModel(context as Application)
        }
        model
    }

    private fun user(savers: Int = 0, streak: Int = 0, claimedDaysAgo: Long? = null) = runBlocking {
        val name = "m${System.nanoTime()}"
        database.userDao().insertUser(UserEntity(username = name, email = "$name@test.com",
            passwordHash = "x", englishLevel = "B1", timezone = "UTC", streakSavers = savers,
            currentReadingStreak = streak, habit21dEnabled = false,
            lastDayStreakClaimed = claimedDaysAgo?.let { StreakRules.today("UTC").minusDays(it).toString() }))
    }

    private fun balance(id: Long) = runBlocking { database.userDao().getUserById(id)!!.coinBalance }

    private fun answer(id: Long, correct: Boolean = true) {
        val model = rewards
        InstrumentationRegistry.getInstrumentation().runOnMainSync { model.onQuestionAnswered(id, correct) }
        Thread.sleep(2_000)
    }

    private val messages get() = rewards.notices.value.map { it.message }

    // AC: UC-009/AC-4
    @Test fun theNoticeNamesTheCoinsAndTheReason() {
        answer(user())
        assertTrue("+${CoinRules.QUESTION_REWARD} coins · Correct answer" in messages)
    }

    // AC: UC-009/AC-6
    @Test fun theDailyStreakRewardIsPaidOnlyOnce() {
        val id = user(streak = 5, claimedDaysAgo = 1)
        answer(id)
        answer(id)
        assertEquals(1, messages.count { it.contains("Reading streak") })
        assertEquals(2, messages.count { it.contains("Correct answer") })
    }

    // AC: UC-009/AC-7
    @Test fun aWrongAnswerEarnsNothing() {
        val id = user()
        answer(id, correct = false)
        assertEquals(0, balance(id))
        assertTrue(messages.isEmpty())
    }

    // AC: UC-009/AC-8
    @Test fun aFailedRewardShowsAnError() {
        val id = user()
        val db = database.openHelper.writableDatabase
        db.execSQL("CREATE TRIGGER fail_coin BEFORE INSERT ON coin_transactions BEGIN SELECT RAISE(ABORT,'test'); END")
        try {
            answer(id)
        } finally {
            db.execSQL("DROP TRIGGER fail_coin")
        }
        assertEquals(0, balance(id))
        assertTrue("Could not add your coins. Your balance was not changed." in messages)
    }

    // AC: UC-010/AC-11
    @Test fun usingSaversIsAnnounced() {
        answer(user(savers = 2, streak = 5, claimedDaysAgo = 3))
        assertTrue("Used 2 Streak Saver(s). Your streak is protected." in messages)
    }
}
