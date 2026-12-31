package data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import data.entity.UserEntity
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

// UC-010 Streak Savers. Rule: BR-002 section 3.
@RunWith(AndroidJUnit4::class)
class StreakSaverDaoTest {

    private lateinit var database: AppDatabase
    private val zone = "Asia/Ho_Chi_Minh"

    @Before
    fun setUp() {
        database = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext<Context>(), AppDatabase::class.java
        ).allowMainThreadQueries().build()
    }

    @After
    fun tearDown() = database.close()

    private fun daysAgo(days: Long) = StreakRules.today(zone).minusDays(days).toString()

    private suspend fun user(savers: Int = 0, coins: Int = 0, lastClaimed: Long = 3, habit: Boolean = false) =
        database.userDao().insertUser(
            UserEntity(
                username = "saver", email = "saver@test.com", passwordHash = "x", englishLevel = "B1",
                timezone = zone, coinBalance = coins, streakSavers = savers,
                currentReadingStreak = 5, longestStreak = 5,
                lastDayStreakClaimed = daysAgo(lastClaimed), habit21dEnabled = habit
            )
        )

    private suspend fun load(id: Long) = database.userDao().getUserById(id)!!

    // AC: UC-010/AC-9
    @Test
    fun buyingASaverTakesCoinsAndAddsOne() = runBlocking {
        val id = user(coins = 30)
        assertTrue(database.rewardDao().buySaver(id, CoinRules.STREAK_SAVER_PRICE))
        assertEquals(30 - CoinRules.STREAK_SAVER_PRICE, load(id).coinBalance)
        assertEquals(1, load(id).streakSavers)
    }

    // AC-partial: UC-010/AC-13
    @Test
    fun aSaverCannotBeBoughtWithoutEnoughCoins() = runBlocking {
        val id = user(coins = CoinRules.STREAK_SAVER_PRICE - 1)
        assertFalse(database.rewardDao().buySaver(id, CoinRules.STREAK_SAVER_PRICE))
        assertEquals(CoinRules.STREAK_SAVER_PRICE - 1, load(id).coinBalance)
        assertEquals(0, load(id).streakSavers)
    }

    // AC: UC-010/AC-10
    @Test
    fun oneSaverIsUsedForEachMissedDay() = runBlocking {
        val id = user(savers = 3, lastClaimed = 3) // two days missed
        assertEquals(2, database.rewardDao().refreshStreak(id))
        assertEquals(1, load(id).streakSavers)
        assertEquals(5, load(id).currentReadingStreak)
        assertEquals(daysAgo(1), load(id).lastDayStreakClaimed)
        // A second check must not use another saver
        assertEquals(0, database.rewardDao().refreshStreak(id))
        assertEquals(1, load(id).streakSavers)
    }

    // AC: UC-010/AC-10
    @Test
    fun tooFewSaversResetTheStreakAndAreKept() = runBlocking {
        val id = user(savers = 1, lastClaimed = 3)
        assertEquals(0, database.rewardDao().refreshStreak(id))
        assertEquals(0, load(id).currentReadingStreak)
        assertEquals(1, load(id).streakSavers)
    }

    // AC: UC-010/AC-10
    @Test
    fun saversAreNotUsedInHabitMode() = runBlocking {
        val id = user(savers = 3, habit = true)
        assertEquals(0, database.rewardDao().refreshStreak(id))
        assertEquals(3, load(id).streakSavers)
        assertEquals(0, load(id).currentReadingStreak)
    }

    // The notification text itself is not tested, only the number it is built from
    // AC-partial: UC-010/AC-11
    @Test
    fun theRewardReportsHowManySaversWereUsed() = runBlocking {
        val id = user(savers = 2, lastClaimed = 3)
        assertEquals(2, database.rewardDao().rewardCorrectAnswer(id).saversUsed)
    }
}
